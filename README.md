# CS-342 Course Projects

<img width="130" height="145" alt="capital-university" src="https://github.com/user-attachments/assets/9c54c09a-8d41-4d43-90d2-c283edc93fc2" align="right" />

**Faculty of Computing and Artificial Intelligence**
**Capital University** *~(Formerly Helwan University)*

**Course:** Operating Systems-2  (CS-342)  
**Instructor:** Dr. Mohammed El-Said
**Academic Year:** 2026/2027

<br>


---

## Project Overview

**Project #5 — Make a Square** is a multithreaded Java 25 & JavaFX puzzle solver that assembles a complete **`4 × 4` square (`16` cells)** from a set of puzzle pieces using parallel backtracking and real-time visualization.

Users can configure puzzle pieces either from the **7 standard Tetris pieces** (`I, O, T, L, J, S, Z`) or by loading a **custom `.txt` puzzle file**, control whether horizontal flipping is allowed, tune visualization delay (`0–250 ms`), and watch every worker thread explore its assigned orientation branch simultaneously.

### Key Features & Multithreading Architecture

- **Parallel Orientation Search (`solver` module)**
  - `SolverCoordinator` runs search orchestration on a dedicated background coordinator thread so the JavaFX Application Thread never blocks.
  - For each anchor piece, the coordinator spawns one `SolverWorker` per unique orientation onto a fixed worker thread pool (`ExecutorService`) and awaits batch completion before trying the next anchor piece if no solution is found.
  - Every `SolverWorker` owns an isolated `4 × 4` `Board`, eliminating shared-board lock contention during recursive backtracking.
- **OS Synchronization & Concurrency Primitives**
  - **Bounded Concurrency (`Semaphore`)**: Fair permits cap simultaneously active worker threads based on available CPU cores.
  - **Batch Synchronization (`CountDownLatch`)**: Coordinates completion of all orientation workers in a batch before moving to the next anchor piece.
  - **Pause / Resume Signaling (`ReentrantLock` + `Condition`)**: Cleanly suspends and wakes workers without busy waiting.
  - **Lock-Free Solution Deduplication (`ConcurrentHashMap`)**: `SolutionStore` hashes every completed `4 × 4` grid and atomically deduplicates unique solutions discovered across concurrent threads.
  - **Cooperative Cancellation & Stale-Run Isolation (`AtomicBoolean`, `AtomicLong`)**: Stops active workers immediately on user cancellation or window close and ignores late callbacks from prior runs.
- **Real-Time JavaFX GUI (`ui` module)**
  - Cross-platform undecorated window (`StageStyle.UNDECORATED`) with a custom title bar, screen-aware `Screen.getVisualBounds()` maximize/restore, and smooth 8-direction edge/corner resizing (`WindowResizeHelper`).
  - Left control panel with 7 Tetris piece steppers + mini-previews, `.txt` file loader (`PuzzleInputParser`), live `Cells: X / 16` area budget indicator, horizontal flip toggle, animation delay slider, and inline validation feedback.
  - Lock-free frame-coalesced `BoardView` cards (`AtomicReference` + `AtomicBoolean`) displaying each worker's isolated `4 × 4` board and live status badge (`RUNNING`, `COMPLETED`, `CANCELLED`, `FAILED`) without flooding the JavaFX event queue at `0 ms` delay.
  - Dedicated **Solutions** tab presenting all discovered unique solutions both as `4 × 4` visual mini-boards and in the exact `SolutionFormatter` text output (or `"No solution possible"`), with one-click clipboard copy.

### Custom `.txt` Input & Output Format

Custom puzzle files list the piece count on the first line, followed for each piece by `rows cols` and `rows` lines of `0`/`1` cells (`1` = solid cell, `0` = placeholder):

```text
4
2 3
111
101
...
```

Discovered solutions are formatted as `4 × 4` grids where each cell contains the `1`-based ID of the piece occupying it (or `No solution possible` when no arrangement exists):

```text
1112
1412
3422
3442
```

### Architecture Documentation

- Class Diagram: [docs/class_diagram.md](docs/class_diagram.md)
- Assignment Specification: [docs/guidelines/project#5_make_square.pdf](docs/guidelines/project#5_make_square.pdf)

---

## Project Structure

```text
.
┣ .mvn
┃ ┣ jvm.config                                # GraalVM / JDK 25 runtime flags for Maven
┃ ┗ wrapper                                   # Maven Wrapper binaries & properties
┣ docs
┃ ┣ class_diagram.md                          # Mermaid UML class diagram (model, solver, ui)
┃ ┗ guidelines
┃   ┣ project#5_make_square.pdf               # Assignment specification
┃   ┗ project_cover.pdf                       # Course project cover sheet
┣ src
┃ ┗ main
┃   ┣ java
┃   ┃ ┣ module-info.java                      # JPMS module descriptor (JavaFX + package exports)
┃   ┃ ┗ edu/fcai/os2/make_square_multithreading_game
┃   ┃   ┣ Launcher.java                       # Non-Application entry point launching JavaFX
┃   ┃   ┣ model                               # Immutable puzzle domain, parser & solution formatting
┃   ┃   ┃ ┣ Board.java                        # Fixed 4x4 board placement & snapshot operations
┃   ┃   ┃ ┣ Piece.java                        # Piece representation & unique orientation generation
┃   ┃   ┃ ┣ PieceOrientation.java             # Immutable orientation record (shape, rotation, flip)
┃   ┃   ┃ ┣ PieceType.java                    # Standard 7 Tetris piece definitions (I, O, T, L, J, S, Z)
┃   ┃   ┃ ┣ PuzzleInputParser.java            # Parser & validator for custom .txt puzzle files
┃   ┃   ┃ ┣ Solution.java                     # Immutable completed 4x4 grid with structural hash
┃   ┃   ┃ ┣ SolutionFormatter.java            # Assignment-compliant text output formatter
┃   ┃   ┃ ┣ SolutionStore.java                # Thread-safe ConcurrentHashMap solution deduplicator
┃   ┃   ┃ ┣ SolverConfig.java                 # Validated run configuration record
┃   ┃   ┃ ┗ WorkerStatus.java                 # Worker lifecycle states (RUNNING, COMPLETED, CANCELLED, FAILED)
┃   ┃   ┣ solver                              # Parallel backtracking engine & observer contract
┃   ┃   ┃ ┣ SolverCoordinator.java            # Anchor-batch dispatcher, pool & synchronization manager
┃   ┃   ┃ ┣ SolverObserver.java               # Thread-safe callback interface between solver and GUI
┃   ┃   ┃ ┗ SolverWorker.java                 # Per-orientation backtracking worker with isolated Board
┃   ┃   ┗ ui                                  # JavaFX presentation layer
┃   ┃     ┣ BoardView.java                    # Reusable 4x4 board card with lock-free frame coalescing
┃   ┃     ┣ MakeSquareApplication.java        # JavaFX Application setup, undecorated stage & shutdown hook
┃   ┃     ┣ MakeSquareController.java         # FXML controller & SolverObserver implementation
┃   ┃     ┗ WindowResizeHelper.java           # Cross-platform 8-direction frameless window resizer
┃   ┗ resources
┃     ┗ edu/fcai/os2/make_square_multithreading_game/ui
┃       ┣ main.fxml                           # Custom title bar, sidebar controls, telemetry & tab views
┃       ┗ styles.css                          # Solid dark charcoal & matte black JavaFX stylesheet
┗ pom.xml                                     # Maven build targeting JDK/GraalVM 25 & OpenJFX 21
```

---


## Getting Started
> Make Sure than you have installed [**JDK 25**](https://download.oracle.com/java/25/archive/jdk-25.0.5.0.3_windows-x64_bin.exe), [**JavaFX**](https://gluonhq.com/products/javafx/) and [**Git**](https://github.com/git-for-windows/git/releases/download/v2.56.1.windows.1/Git-2.56.1-64-bit.exe) on your machine.

1. Clone the repository
```bash
git clone https://github.com/abdelhalimyasser/make_square_multithreading_game.git
cd make_square_multithreading_game
```
2. Do your work then
```bash
git add .
git commit -m "add your message's" -m "Co-authored-by: `git config user.name` <`git config user.email`>"
```

3. Push your changes
```bash
git push origin main
```

4. Pull the latest changes for the other members  *do this before starting your work*
```bash
git pull origin main
```

5. Run the project using your IDE or command line.
```bash
./mvnw javafx:run
```

---
<p align="center">
  <strong>FCAI – Capital University ~ (Formerly Helwan University) </strong><br>
  Operating Systems-2 · CS-342 · Final Project · 2026/2027<br>
</p>
