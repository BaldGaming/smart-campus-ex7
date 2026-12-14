package il.ac.braude.parking.server.persistence;

import il.ac.braude.parking.common.ParkingSpotDTO;
import il.ac.braude.parking.server.ParkingSpotRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.RollbackException;
import jakarta.persistence.TypedQuery;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Hibernate / JPA implementation of ParkingSpotRepository (Exercise 7).
 *
 * Notice the Dependency Inversion Principle (DIP):
 * - Implements the exact same ParkingSpotRepository interface as JdbcParkingSpotRepository.
 * - SmartCampusServer, parking-common, and parking-client (JavaFX 25 GUI) require ZERO changes!
 */
public class JpaParkingSpotRepository implements ParkingSpotRepository {

    @Override
    public List<ParkingSpotDTO> findByZone(String zoneName) throws SQLException {
        try (EntityManager em = JpaUtil.createEntityManager()) {
            TypedQuery<ParkingSpotEntity> query = em.createQuery(
                    "SELECT p FROM ParkingSpotEntity p WHERE p.zoneName = :zone ORDER BY p.spotId",
                    ParkingSpotEntity.class);
            query.setParameter("zone", zoneName);
            return query.getResultList().stream().map(ParkingSpotEntity::toDto).toList();
        }
    }

    @Override
    public Optional<ParkingSpotDTO> findById(String spotId) throws SQLException {
        try (EntityManager em = JpaUtil.createEntityManager()) {
            ParkingSpotEntity entity = em.find(ParkingSpotEntity.class, spotId);
            return Optional.ofNullable(entity).map(ParkingSpotEntity::toDto);
        }
    }

    /**
     * Reserves a spot only if it is still available at the caller's expected version.
     * The explicit check rejects stale clients. {@code @Version} covers the gap between
     * that check and the commit, so only one of several concurrent callers can win.
     */
    @Override
    public Optional<ParkingSpotDTO> reserveSpot(String spotId, String studentId, int expectedVersion) throws SQLException {
        try (EntityManager em = JpaUtil.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                ParkingSpotEntity entity = em.find(ParkingSpotEntity.class, spotId);
                if (entity == null || !entity.isAvailable() || entity.getVersion() != expectedVersion) {
                    return Optional.empty();
                }
                entity.setStatus("RESERVED");
                entity.setReservedBy(studentId);
                tx.commit();
                return Optional.of(entity.toDto());
            } catch (OptimisticLockException | RollbackException conflict) {
                return Optional.empty();
            } finally {
                rollbackIfActive(tx);
            }
        }
    }

    @Override
    public Optional<ParkingSpotDTO> releaseSpot(String spotId, String studentId) throws SQLException {
        try (EntityManager em = JpaUtil.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                ParkingSpotEntity entity = em.find(ParkingSpotEntity.class, spotId);
                if (entity == null || !"RESERVED".equals(entity.getStatus())
                        || !studentId.equals(entity.getReservedBy())) {
                    return Optional.empty();
                }
                entity.setStatus("AVAILABLE");
                entity.setReservedBy(null);
                tx.commit();
                return Optional.of(entity.toDto());
            } catch (OptimisticLockException | RollbackException conflict) {
                return Optional.empty();
            } finally {
                rollbackIfActive(tx);
            }
        }
    }

    /**
     * Bulk JPQL updates bypass the persistence context, which is safe here because
     * the EntityManager is used for this statement only.
     */
    @Override
    public void resetAllSpotsForTesting() throws SQLException {
        try (EntityManager em = JpaUtil.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                em.createQuery("UPDATE ParkingSpotEntity p SET p.status = 'AVAILABLE', p.reservedBy = NULL, p.version = 1")
                        .executeUpdate();
                tx.commit();
            } finally {
                rollbackIfActive(tx);
            }
        }
    }

    /** Ends rejected or failed transactions so closing the EntityManager frees the connection. */
    private static void rollbackIfActive(EntityTransaction tx) {
        if (tx.isActive()) {
            tx.rollback();
        }
    }
}
