# Smart Campus Parking - Exercise 7 Submission

## Team Details
* **Student 1:** Itay Rosen | [ID]
* **Student 2:** [Full Name] | [ID]
* **GitHub Repository:** [https://github.com/BaldGaming/smart-campus-ex7](https://github.com/BaldGaming/smart-campus-ex7)
* **Course:** 61756 - Software Engineering Methods, Braude College of Engineering, Karmiel

## 4-Layer Architecture Over Hibernate / JPA
* **Layer 1 (`ocsf.*`) + Layer 2 (`braude-ocsf-plus`):** Standalone reusable communication framework (untouched).
* **Layer 3 (`parking-common`):** Pure immutable `Serializable` DTO records (`ParkingSpotDTO`, `ReserveSpotRequest`, `ReleaseSpotRequest`) with zero Hibernate dependencies.
* **Layer 3 (`parking-server` -> `persistence`):** `ParkingSpotEntity` (`@Entity`, `@Table("parking_spots")`, `@Version`) + `JpaParkingSpotRepository` implementing `ParkingSpotRepository` (Dependency Inversion Principle), keeping `SmartCampusServer` unchanged.
* **Layer 4 (`parking-client`):** `JavaFX 25` + `AtlantaFX 3.0.0` GUI (`ParkingBoardController` + `ParkingClientService`) running over the JPA backend with zero client edits.

## Build & Run Instructions
1. Execute `sql/schema.sql` on MySQL 8.0+ (port `3306`) to initialize `smart_campus_parking.parking_spots`.
2. Open `pom.xml` in IntelliJ IDEA Ultimate (BellSoft Liberica **Full** JDK 25) and click **Sync All Maven Projects** (`Ctrl + Shift + O`).
3. If your MySQL root password is not `root`, set the `DB_PASSWORD` environment variable in the run and test configurations.
4. Run all 5 JUnit 5 suites (`18/18` tests): `OcsfPlusFrameworkTest` (1/1), `JpaParkingSpotRepositoryTest` (5/5), `ParkingServerIntegrationTest` (5/5 over JPA), `ParkingClientServiceTest` (2/2), and `ParkingBoardControllerTest` (5/5).
5. Live demo (`Run -> Run...`): Start `1. SmartCampusServer (Port 5555)` (Hibernate SQL prints in the console), then `2. JavaFX Client - Student 1 (S-1001)` and `3. JavaFX Client - Student 2 (S-2002)`.

## Concurrency & AI Verification Summary
* **Optimistic Locking (`TODO 1`, `TODO 3`):** `reserveSpot` rejects a stale `expectedVersion` up front, and `@Version` makes Hibernate add `and version=?` to the `UPDATE`, so only one of 10 concurrent threads can commit.
* **Transaction Safety:** Every write path rolls back in `finally`. Closing an `EntityManager` with an active transaction does not release its connection (it exhausted Hibernate's built-in pool after 20 calls in a local check).
* **AI Workflows:** Used AI to review the `reserveSpot` transaction handling and to generate `test05_staleVersionAndEntityNonSerializableEnforced` (`TODO 5`), verified in JUnit 5.
* **Known Limitation:** `RollbackException` also wraps non-locking commit failures (for example a `studentId` longer than 50 characters), which the server reports as `CONFLICT`.

## Verification Checklist
- [x] `OcsfPlusFrameworkTest` (1/1) - PASSED
- [x] `JpaParkingSpotRepositoryTest` (5/5, including AI-generated `test05`) - PASSED
- [x] `ParkingServerIntegrationTest` (5/5 end-to-end over JPA) - PASSED
- [x] `ParkingClientServiceTest` (2/2) + `ParkingBoardControllerTest` (5/5) - PASSED
