# 🤖 ActiveBrowser Autopilot

ActiveBrowser Autopilot is an advanced, high-performance, LLM-powered browser automation companion for Android. Written in **Kotlin + Jetpack Compose**, it enables users to issue natural language objectives (e.g., *"Find the latest news on AI and bookmark it"* or *"Navigate to Wikipedia and look up Quantum Mechanics"*) and watch as an autonomous AI agent executes exact clicks, keystrokes, navigation commands, and visual analysis live in a split-screen viewport.

---

## 🎨 visual Interface & Core Capabilities

- **Natural Language Autopilot Bar**: A top-anchored prominent prompt field allowing instant dispatch of goals to the agent.
- **Tri-State Viewport Splitter**: Toggle on-the-fly between:
  - 📱 **Full Viewport / Background Mode**: Complete focus on the active web transaction.
  - 🥞 **Vertical Stack**: Perfect for standard portrait smartphone screens.
  - 🖥️ **Side-by-Side Horizontal Stack**: Maximizes landscape and tablet form factors.
- **Advanced Terminal Drawer**: Inspect precise thoughts, actions (`exec: click`, `exec: input`, `navigate`, `scroll`), and execution payload updates.
- **Instant Model Presets**: Instantly switch between high-grade nodes (NVIDIA Qwen 122B Web Reasoning node, ngrok-exposed local Llama.cpp nodes, or native local low-latency cloud intelligence).

---

## 🚀 Workflow Setup Guide & Dev Setup

Follow this guide to get ActiveBrowser Autopilot running locally or configured inside your continuous integration (CI) workflow:

### 1. Prerequisites
- **JDK**: Version 17 is required.
- **Android SDK**: API Level 34 (Android 14) or higher is recommended.
- **Gradle**: Build environment powered by modern Gradle with Kotlin DSL.

### 2. General Build Commands
To compile and assemble the debug installation packages:
```bash
# Clean project (only recommended for major dependency updates)
gradle clean

# Compile the applet and sync all dependencies
gradle assembleDebug
```

### 3. Local JVM Testing
The project contains a thorough local unit and integration testing suite. You can execute these on the JVM without needing an emulator:
```bash
# Run all local Robolectric integration and JUnit tests
gradle :app:testDebugUnitTest
```

### 4. Continuous Integration (CI) Workflow Setup
To set up automatic compilation and regression verification for every push or pull-request on GitHub, add the following workflow file under `.github/workflows/android.yml`:

```yaml
name: Android CI Lifecycle

on:
  push:
    branches: [ main, master, develop ]
  pull_request:
    branches: [ main, master, develop ]

jobs:
  build:
    name: Build & Test
    runs-on: ubuntu-latest

    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Setup JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'zulu'
          java-version: '17'
          cache: 'gradle'

      - name: Grant Execute Permissions for Gradle
        run: chmod +x gradlew || true

      - name: Run JVM Unit Tests
        run: gradle :app:testDebugUnitTest

      - name: Compile Debug APK
        run: gradle assembleDebug
```

---

## 📁 Repository Directory Structure

The key functional modules are laid out as follows:

```text
├── app/
│   ├── src/main/java/com/example/
│   │   ├── data/             # Local database, database entities, and persistence layers
│   │   ├── domain/           # Core workflow engines: AgentExecutionEngine, Interactive elements, etc.
│   │   ├── presentation/     # UI Layer: Jetpack Compose files (AgentScreens), ViewModels (BrowserAgentViewModel)
│   │   └── MainActivity.kt   # App initiation and modern window inset configs
│   ├── src/main/res/         # Graphic assets, system strings, values, and vector drawables
│   └── build.gradle.kts      # App-level dependencies (Jetpack Compose, Room, Kotlin Serialization)
├── gradle/
│   └── libs.versions.toml    # Centrally managed catalog containing vetted dependency versions
└── metadata.json             # AI Studio platform configuration & permission descriptors
```

---

## 📂 Sample / Test Images Configuration

Since modern adaptive visual styling is key, you can find the application's icon structure and assets inside:
- `/app/src/main/res/drawable/`: Home screen adaptive XML definitions matching Material Design guidelines.
- To use custom mock screenshot workflows in your tests, store template PNG views inside `/app/src/test/resources/screenshots` for quick comparison. The UI components are tagged with unique `testTag` IDs (e.g., `browser_autopilot_input`, `browser_autopilot_run_btn`) to make automation testing robust and fully maintainable.

---

## 🛠️ Extensible Custom LLM Presets

You can easily adjust or customize system presets inside `AgentScreens.kt`. Active presets include:
1. **NVIDIA Qwen 3.5 (Primary)**: Optimized web scraper and reasoning node.
2. **Llama.cpp Backend (Alternate)**: Clean JSON compiler via tunnels (`ngrok`).
3. **Gemini 3.5 Flash (Built-in)**: Cloud-native intelligent decision worker.

Unlock your full-scale browser automation with **ActiveBrowser Autopilot**!
