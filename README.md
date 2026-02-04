# Flutter Utils RB

A powerful IntelliJ Platform plugin that streamlines Flutter development by automating feature creation and project setup.

## Features

### 🚀 Create Flutter Feature Structure
Quickly generate a complete Flutter feature structure with a single click:
- **Right-click** on any directory in your Flutter project
- Select **New → Feature**
- Enter the feature name and optionally mark it as a screen
- Automatically creates:
  - `presentation/` - Contains `{name}_view.dart`
  - `data/` - Contains `{name}_state.dart` (with Freezed)
  - `provider/` - Contains `{name}_controller.dart` (with Riverpod)
  - `widget/` - Empty directory for custom widgets

### 📱 Screen Route Auto-Generation
When creating a screen feature:
- Automatically adds route configuration to `lib/services/routes/app_router.dart`
- Generates `@TypedGoRoute` annotation with proper path
- Adds import statements automatically
- Runs `build_runner` to generate Freezed files

### 🎯 Create Flutter Project from Template
Start new Flutter projects quickly:
- Clone from a pre-configured GitHub template
- Customizable project name and location
- Streamlined project setup

## Installation

### From JetBrains Marketplace
1. Open IntelliJ IDEA / Android Studio
2. Go to **File → Settings → Plugins** (or **Preferences → Plugins** on macOS)
3. Search for "Flutter Utils RB"
4. Click **Install**
5. Restart the IDE

### Manual Installation
1. Download the latest release from the [Releases](../../releases) page
2. Go to **File → Settings → Plugins**
3. Click the gear icon → **Install Plugin from Disk...**
4. Select the downloaded `.zip` file
5. Restart the IDE

## Usage

### Creating a Feature

1. **Right-click** on the directory where you want to create the feature (e.g., `lib/src/features/`)
2. Navigate to **New → Feature**
3. Enter the feature name (e.g., "splash", "login", "home")
4. Check **"Is Screen"** if this feature represents a screen that needs routing
5. Click **OK**

The plugin will:
- Create the complete folder structure
- Generate Dart files with proper templates
- Add route configuration (if "Is Screen" is checked)
- Run `build_runner` to generate Freezed files

### Creating a Project from Template

1. Go to **File → New → Flutter Project from Template**
2. Enter project name and location
3. Click **OK**

## Requirements

- IntelliJ IDEA 2023.1+ or Android Studio
- Flutter SDK installed and configured
- Dart plugin enabled

## Project Structure

The plugin generates the following structure for each feature:

```
{feature_name}_screen/          (or {feature_name} if not a screen)
├── presentation/
│   └── {feature_name}_view.dart
├── data/
│   └── {feature_name}_state.dart
├── provider/
│   └── {feature_name}_controller.dart
└── widget/
```

## Generated Code Templates

### View Template
Uses `HookConsumerWidget` with Riverpod integration.

### State Template
Uses Freezed for immutable state management.

### Controller Template
Uses Riverpod's `NotifierProvider` pattern.

## Configuration

### App Router Path
The plugin expects `app_router.dart` at:
```
lib/services/routes/app_router.dart
```

Make sure your Flutter project follows this structure for automatic route generation.

## Troubleshooting

### Build Runner Not Running
- Ensure Flutter SDK is properly configured
- Check that `pubspec.yaml` exists in the project root
- Verify `build_runner` is added to `dev_dependencies` in `pubspec.yaml`

### Route Not Added
- Ensure `lib/services/routes/app_router.dart` exists
- Check that the feature was marked as "Is Screen"
- Verify the file path is correct

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

## License

This project is licensed under the Apache License 2.0 - see the LICENSE file for details.

## Support

For issues, feature requests, or questions:
- Open an issue on [GitHub](../../issues)
- Check existing issues for solutions

$H$H Predefined Run/Debug configurations

Within the default project structure, there is a `.run` directory provided containing predefined *Run/Debug
configurations* that expose corresponding Gradle tasks:

| Configuration name | Description                                                                                                                                                                         |
|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Run Plugin         | Runs [`:runIde`][gh:intellij-platform-gradle-plugin-runIde] IntelliJ Platform Gradle Plugin task. Use the *Debug* icon for plugin debugging.                                        |
| Run Tests          | Runs [`:test`][gradle:lifecycle-tasks] Gradle task.                                                                                                                                 |
| Run Verifications  | Runs [`:verifyPlugin`][gh:intellij-platform-gradle-plugin-verifyPlugin] IntelliJ Platform Gradle Plugin task to check the plugin compatibility against the specified IntelliJ IDEs. |

> [!NOTE]
> You can find the logs from the running task in the `idea.log` tab.

## Publishing the plugin

> [!TIP]
> Make sure to follow all guidelines listed in [Publishing a Plugin][docs:publishing] to follow all recommended and
> required steps.

Releasing a plugin to [JetBrains Marketplace](https://plugins.jetbrains.com) is a straightforward operation that uses
the `publishPlugin` Gradle task provided by
the [intellij-platform-gradle-plugin][gh:intellij-platform-gradle-plugin-docs].

You can also upload the plugin to the [JetBrains Plugin Repository](https://plugins.jetbrains.com/plugin/upload)
manually via UI.

## Useful links

- [IntelliJ Platform SDK Plugin SDK][docs]
- [IntelliJ Platform Gradle Plugin Documentation][gh:intellij-platform-gradle-plugin-docs]
- [IntelliJ Platform Explorer][jb:ipe]
- [JetBrains Marketplace Quality Guidelines][jb:quality-guidelines]
- [IntelliJ Platform UI Guidelines][jb:ui-guidelines]
- [JetBrains Marketplace Paid Plugins][jb:paid-plugins]
- [IntelliJ SDK Code Samples][gh:code-samples]

[docs]: https://plugins.jetbrains.com/docs/intellij

[docs:intro]: https://plugins.jetbrains.com/docs/intellij/intellij-platform.html?from=IJPluginTemplate

[docs:plugin.xml]: https://plugins.jetbrains.com/docs/intellij/plugin-configuration-file.html?from=IJPluginTemplate

[docs:publishing]: https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html?from=IJPluginTemplate

[file:plugin.xml]: ./src/main/resources/META-INF/plugin.xml

[gh:code-samples]: https://github.com/JetBrains/intellij-sdk-code-samples

[gh:intellij-platform-gradle-plugin]: https://github.com/JetBrains/intellij-platform-gradle-plugin

[gh:intellij-platform-gradle-plugin-docs]: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html

[gh:intellij-platform-gradle-plugin-runIde]: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-tasks.html#runIde

[gh:intellij-platform-gradle-plugin-verifyPlugin]: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-tasks.html#verifyPlugin

[gradle:lifecycle-tasks]: https://docs.gradle.org/current/userguide/java_plugin.html#lifecycle_tasks

[jb:github]: https://github.com/JetBrains/.github/blob/main/profile/README.md

[jb:forum]: https://platform.jetbrains.com/

[jb:quality-guidelines]: https://plugins.jetbrains.com/docs/marketplace/quality-guidelines.html

[jb:paid-plugins]: https://plugins.jetbrains.com/docs/marketplace/paid-plugins-marketplace.html

[jb:quality-guidelines]: https://plugins.jetbrains.com/docs/marketplace/quality-guidelines.html

[jb:ipe]: https://jb.gg/ipe

[jb:ui-guidelines]: https://jetbrains.github.io/ui