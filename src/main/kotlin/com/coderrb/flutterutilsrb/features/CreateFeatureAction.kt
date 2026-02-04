package com.coderrb.flutterutilsrb.features

import com.coderrb.flutterutilsrb.pascalCase
import com.coderrb.flutterutilsrb.snakeCase
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessOutput
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileTypes.PlainTextLanguage
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.*
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.io.File
import javax.swing.*

class CreateFeatureAction : AnAction("Create Feature") {
    private val logger = Logger.getInstance(CreateFeatureAction::class.java)

    override fun update(e: AnActionEvent) {
        // Only check if project exists - all other validation happens in actionPerformed
        // This avoids threading issues with accessing data keys in update method
        e.presentation.isEnabledAndVisible = e.project != null
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val directory = getTargetDirectory(e)

        if (directory == null) {
            Messages.showErrorDialog(
                project,
                "Please select a directory to create the feature in.",
                "No Directory Selected"
            )
            return
        }

        val dialog = FeatureNameDialog(project)
        if (dialog.showAndGet()) {
            val featureName = dialog.featureName
            val isScreen = dialog.isScreen

            if (featureName.isBlank()) {
                Messages.showErrorDialog(project, "Feature name cannot be empty", "Error")
                return
            }

            var createdFeatureDir: PsiDirectory? = null
            WriteCommandAction.runWriteCommandAction(project) {
                try {
                    val baseName = featureName.snakeCase()
                    val finalName = if (isScreen) {
                        "${baseName}_screen"
                    } else {
                        baseName
                    }
                    createdFeatureDir = createFeature(directory, finalName, baseName)
                } catch (ex: Exception) {
                    Messages.showErrorDialog(project, "Failed to create feature: ${ex.message}", "Error")
                    return@runWriteCommandAction
                }
            }
            
            // If it's a screen, add route to app_router.dart (outside WriteCommandAction for separate transaction)
            logger.info("isScreen: $isScreen, createdFeatureDir: ${createdFeatureDir?.virtualFile?.path}")
            if (isScreen && createdFeatureDir != null) {
                WriteCommandAction.runWriteCommandAction(project) {
                    try {
                        val baseName = featureName.snakeCase()
                        logger.info("Calling addRouteToAppRouter with baseName: $baseName")
                        addRouteToAppRouter(project, baseName, createdFeatureDir!!)
                    } catch (ex: Exception) {
                        logger.error("Failed to add route: ${ex.message}", ex)
                        Messages.showWarningDialog(
                            project,
                            "Feature created but failed to add route to app_router.dart: ${ex.message}",
                            "Route Addition Warning"
                        )
                    }
                }
            } else {
                logger.warn("Route not added: isScreen=$isScreen, createdFeatureDir=${createdFeatureDir?.virtualFile?.path}")
            }

            // Run build_runner after creating feature in background thread
            ApplicationManager.getApplication().executeOnPooledThread {
                runBuildRunner(project)
            }
        }
    }

    private fun getTargetDirectory(e: AnActionEvent): PsiDirectory? {
        val project = e.project ?: return null
        val psiManager = PsiManager.getInstance(project)

        // Try to get directory from PSI element (right-click on folder)
        val psiElement = e.getData(CommonDataKeys.PSI_ELEMENT)
        if (psiElement is PsiDirectory) {
            return psiElement
        }

        // Try to get from navigatable (New menu context)
        val navigatable = e.getData(CommonDataKeys.NAVIGATABLE)
        if (navigatable is PsiDirectory) {
            return navigatable
        }

        // Try to get from virtual file
        val virtualFile = e.getData(CommonDataKeys.VIRTUAL_FILE)
        if (virtualFile != null && virtualFile.isDirectory) {
            return psiManager.findDirectory(virtualFile)
        }

        // Try to get from virtual file array (for New menu when multiple files selected)
        val virtualFiles = e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY)
        if (virtualFiles != null && virtualFiles.isNotEmpty()) {
            for (file in virtualFiles) {
                if (file.isDirectory) {
                    return psiManager.findDirectory(file)
                }
            }
        }

        return null
    }

    private fun runBuildRunner(project: Project) {
        ApplicationManager.getApplication().invokeLater {
            try {
                logger.info("Starting build_runner execution")
                val projectRoot = findFlutterProjectRoot(project)
                if (projectRoot == null) {
                    logger.warn("Flutter project root not found")
                    Messages.showWarningDialog(
                        project,
                        "Flutter project root not found. Please ensure you're in a Flutter project.",
                        "Build Runner"
                    )
                    return@invokeLater
                }

                logger.info("Project root: ${projectRoot.absolutePath}")

                // Check if pubspec.yaml exists
                val pubspecFile = File(projectRoot, "pubspec.yaml")
                if (!pubspecFile.exists()) {
                    logger.warn("pubspec.yaml not found at ${pubspecFile.absolutePath}")
                    return@invokeLater
                }

                // Try to find Flutter command - check common locations
                val flutterCommand = findFlutterCommand() ?: "flutter"
                logger.info("Using Flutter command: $flutterCommand")

                val commandLine = GeneralCommandLine(
                    flutterCommand,
                    "pub",
                    "run",
                    "build_runner",
                    "build",
                    "--delete-conflicting-outputs"
                )
                    .withWorkDirectory(projectRoot)

                // Copy environment variables
                val env = System.getenv()
                env.forEach { (key, value) ->
                    commandLine.withEnvironment(key, value)
                }

                logger.info("Executing: ${commandLine.commandLineString}")

                // Execute command in a new terminal window that closes after completion
                val isWindows = System.getProperty("os.name").lowercase().contains("windows")
                val buildCommand = "$flutterCommand pub run build_runner build --delete-conflicting-outputs"

                try {
                    if (isWindows) {
                        // Windows: Open cmd window, execute command, wait a bit, then close
                        val cmd = arrayOf(
                            "cmd.exe", "/c", "start", "cmd.exe", "/c",
                            "cd /d \"${projectRoot.absolutePath}\" && $buildCommand && timeout /t 2 >nul"
                        )
                        Runtime.getRuntime().exec(cmd)
                    } else {
                        // Unix/Linux/Mac: Open terminal, execute command, then close
                        val terminal = System.getenv("TERM") ?: "xterm"
                        val cmd = arrayOf(
                            terminal, "-e", "bash", "-c",
                            "cd \"${projectRoot.absolutePath}\" && $buildCommand; sleep 2"
                        )
                        Runtime.getRuntime().exec(cmd)
                    }
                    logger.info("Command executed in new terminal window (will close after completion)")
                } catch (ex: Exception) {
                    logger.error("Failed to open terminal: ${ex.message}", ex)
                    // Fallback: use OSProcessHandler
                    val processHandler = OSProcessHandler(commandLine)
                    processHandler.startNotify()
                }
            } catch (ex: Exception) {
                logger.error("Exception while running build_runner: ${ex.message}", ex)
                Messages.showErrorDialog(
                    project,
                    "Failed to run build_runner: ${ex.message}",
                    "Build Runner Error"
                )
            }
        }
    }

    private fun findFlutterCommand(): String? {
        val isWindows = System.getProperty("os.name").lowercase().contains("windows")
        val flutterExe = if (isWindows) "flutter.bat" else "flutter"

        // Try to find Flutter in common locations
        val flutterPaths = listOf(
            System.getenv("FLUTTER_ROOT")?.let { "$it/bin/$flutterExe" },
            System.getenv("FLUTTER_HOME")?.let { "$it/bin/$flutterExe" },
            System.getProperty("user.home")?.let { "$it/flutter/bin/$flutterExe" },
            System.getProperty("user.home")?.let { "$it/.flutter/bin/$flutterExe" }
        )

        for (path in flutterPaths) {
            if (path != null) {
                val file = File(path)
                if (file.exists() && file.canExecute()) {
                    return file.absolutePath
                }
            }
        }

        // If not found, return the executable name to use from PATH
        return flutterExe
    }

    private fun findFlutterProjectRoot(project: Project): File? {
        val basePath = project.basePath ?: return null
        var currentDir = File(basePath)

        // Walk up the directory tree to find pubspec.yaml
        while (currentDir.exists() && currentDir.isDirectory) {
            val pubspecFile = File(currentDir, "pubspec.yaml")
            if (pubspecFile.exists()) {
                return currentDir
            }
            val parent = currentDir.parentFile
            if (parent == null || parent == currentDir) {
                break
            }
            currentDir = parent
        }

        // If not found, try project base directory
        return File(basePath)
    }

    private fun addRouteToAppRouter(project: Project, baseName: String, featureDirectory: PsiDirectory) {
        logger.info("addRouteToAppRouter called for baseName: $baseName, featureDirectory: ${featureDirectory.virtualFile.path}")
        try {
            val projectRoot = findFlutterProjectRoot(project)
            if (projectRoot == null) {
                logger.warn("Flutter project root not found")
                Messages.showWarningDialog(
                    project,
                    "Could not find Flutter project root. Route was not added to app_router.dart",
                    "Route Addition Warning"
                )
                return
            }
            
            val appRouterPath = File(projectRoot, "lib/services/routes/app_router.dart")
            logger.info("Looking for app_router.dart at: ${appRouterPath.absolutePath}")
            
            if (!appRouterPath.exists()) {
                logger.warn("app_router.dart not found at ${appRouterPath.absolutePath}")
                Messages.showWarningDialog(
                    project,
                    "app_router.dart not found at ${appRouterPath.absolutePath}\n\nRoute was not added.",
                    "Route Addition Warning"
                )
                return
            }

            // Use LocalFileSystem to find the virtual file
            val virtualFile = LocalFileSystem.getInstance().findFileByPath(appRouterPath.absolutePath)
            if (virtualFile == null) {
                logger.warn("Could not find virtual file for app_router.dart at ${appRouterPath.absolutePath}")
                return
            }

            val psiManager = PsiManager.getInstance(project)
            val psiFile = psiManager.findFile(virtualFile) as? PsiFile
            if (psiFile == null) {
                logger.warn("Could not get PSI file for app_router.dart")
                return
            }
            
            logger.info("Found app_router.dart, current content length: ${psiFile.text.length}")

            // Calculate relative import path from app_router.dart to the view file
            val routerDir = File(projectRoot, "lib/services/routes")
            val featureDirPath = featureDirectory.virtualFile.path
            val featureViewFile = File(featureDirPath, "presentation/${baseName}_view.dart")
            val relativePath = calculateRelativePath(routerDir.absolutePath, featureViewFile.absolutePath)
            logger.info("Calculated import path: $relativePath")

            // Read current content
            val currentContent = psiFile.text

            // Generate route class name (PascalCase)
            val routeClassName = "${baseName.pascalCase()}Route"
            val viewClassName = "${baseName.pascalCase()}View"

            // Check if route already exists
            if (currentContent.contains("@TypedGoRoute<$routeClassName>")) {
                logger.info("Route $routeClassName already exists in app_router.dart")
                return
            }

            // Generate import statement (remove .dart extension as per Dart convention)
            val importPathWithoutExtension = relativePath
            val importStatement = "import '$importPathWithoutExtension';"
            
            // Check if import already exists
            val needsImport = !currentContent.contains(importStatement) && !currentContent.contains("${baseName}_view.dart")

            // Generate route code
            val routeCode = """
            
@TypedGoRoute<$routeClassName>(path: '/$baseName')
class $routeClassName extends GoRouteData with $$routeClassName {
  const $routeClassName();

  @override
  Widget build(BuildContext context, GoRouterState state) {
    return const $viewClassName();
  }
}
""".trimIndent()

            // Build new content - always append route at EOF
            val newContent = StringBuilder(currentContent)
            
            // Add import if needed (after last import statement)
            if (needsImport) {
                val lastImportIndex = currentContent.lastIndexOf("import ")
                if (lastImportIndex != -1) {
                    // Find the end of that import line
                    val importLineEnd = currentContent.indexOf('\n', lastImportIndex)
                    if (importLineEnd != -1) {
                        newContent.insert(importLineEnd + 1, "$importStatement\n")
                    } else {
                        // No newline found, find the semicolon and add after it
                        val semicolonIndex = currentContent.indexOf(';', lastImportIndex)
                        if (semicolonIndex != -1) {
                            newContent.insert(semicolonIndex + 1, "\n$importStatement")
                        } else {
                            // Fallback: add after the import
                            newContent.append("\n$importStatement")
                        }
                    }
                } else {
                    // No imports found, add at the beginning
                    newContent.insert(0, "$importStatement\n")
                }
            }
            
            // Always append route code at the very end of file (EOF)
            // Trim trailing whitespace and add route with proper spacing
            val finalContent = newContent.toString().trimEnd()
            val finalText = if (finalContent.isNotEmpty()) {
                if (finalContent.endsWith('\n')) {
                    finalContent + routeCode
                } else {
                    finalContent + "\n\n$routeCode"
                }
            } else {
                routeCode
            }
            
            newContent.clear()
            newContent.append(finalText)

            // Write the updated content directly to the file
            val newContentString = newContent.toString()
            logger.info("New content length: ${newContentString.length}, route code: $routeCode")
            
            try {
                // Write directly to the file system
                Files.write(
                    appRouterPath.toPath(),
                    newContentString.toByteArray(),
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING
                )
                
                // Refresh the VFS to ensure IntelliJ picks up the changes
                virtualFile.refresh(false, true)
                
                // Also refresh the PSI to update the editor
                PsiManager.getInstance(project).dropPsiCaches()
                
                logger.info("Successfully added route $routeClassName to app_router.dart")
                ApplicationManager.getApplication().invokeLater {
                    Messages.showInfoMessage(
                        project,
                        "Route $routeClassName added to app_router.dart",
                        "Route Added"
                    )
                }
            } catch (ex: Exception) {
                logger.error("Failed to write file: ${ex.message}", ex)
                throw ex
            }
        } catch (ex: Exception) {
            logger.error("Failed to add route to app_router.dart: ${ex.message}", ex)
            ApplicationManager.getApplication().invokeLater {
                Messages.showErrorDialog(
                    project,
                    "Failed to add route to app_router.dart: ${ex.message}",
                    "Route Addition Error"
                )
            }
        }
    }

    private fun calculateRelativePath(fromPath: String, toPath: String): String {
        val from = File(fromPath).toPath().normalize()
        val to = File(toPath).toPath().normalize()
        
        val relative = from.relativize(to)
        val relativePath = relative.toString().replace('\\', '/')
        
        // Ensure it starts with ../ if going up, or is relative
        return if (relativePath.startsWith("..") || relativePath.startsWith(".")) {
            relativePath
        } else {
            "../$relativePath"
        }
    }
}

fun createFeature(baseDir: PsiDirectory, folderName: String, baseName: String): PsiDirectory {
    // Create the feature directory directly in the selected folder
    // folderName may or may not include "_screen" suffix depending on user's choice
    // baseName is used for file names (without "_screen" suffix)
    val featureDir = baseDir.createSubdirectory(folderName)

    val presentation = featureDir.createSubdirectory("presentation")
    val data = featureDir.createSubdirectory("data")
    val provider = featureDir.createSubdirectory("provider")
    featureDir.createSubdirectory("widget")

    createDartFile(
        presentation,
        "${baseName}_view.dart",
        viewTemplate(baseName)
    )

    createDartFile(
        data,
        "${baseName}_state.dart",
        stateTemplate(baseName)
    )

    createDartFile(
        provider,
        "${baseName}_controller.dart",
        controllerTemplate(baseName)
    )
    
    return featureDir
}

fun createDartFile(
    dir: PsiDirectory,
    fileName: String,
    content: String
) {
    val factory = PsiFileFactory.getInstance(dir.project)

    val file = factory.createFileFromText(
        fileName,
        PlainTextLanguage.INSTANCE, // Safe even without Dart plugin
        content
    )

    dir.add(file)
}

fun viewTemplate(name: String): String {
    val className = name.pascalCase()

    return """
import 'package:flutter/material.dart';
import 'package:flutter_hooks/flutter_hooks.dart';
import 'package:hooks_riverpod/hooks_riverpod.dart';
import '../provider/${className}_controller.dart';

class ${className}View extends HookConsumerWidget {
  const ${className}View({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
      final state = ref.watch( ${className.lowercase()}ControllerProvider);
      final stateMethods = ref.read( ${className.lowercase()}ControllerProvider.notifier);

    useEffect(() {
      return null;
    }, const []);

    return Scaffold(
      body: Center(
        child: Text('$className Class Content'),
      ),
    );
  }
}
""".trimIndent()
}

fun stateTemplate(name: String): String {
    val className = name.pascalCase()

    return """
import 'package:freezed_annotation/freezed_annotation.dart';

part '${name.snakeCase()}_state.freezed.dart';

@freezed
abstract class ${className}State with _$${className}State {
  const factory ${className}State({
    @Default(false) bool isLoading,
    String? error,
  }) = _${className}State;
}
""".trimIndent()
}

fun controllerTemplate(name: String): String {
    val className = name.pascalCase()
    val fileName = name.snakeCase()

    return """
import 'package:hooks_riverpod/hooks_riverpod.dart';
import '../data/${fileName}_state.dart';

final ${name.snakeCase()}ControllerProvider =
    NotifierProvider<${className}Notifier, ${className}State>(
  ${className}Notifier.new,
);

class ${className}Notifier extends Notifier<${className}State> {

  @override
  ${className}State build() {
    return const ${className}State();
  }
    void updateState(${className}State value) {
    state = value;
  }
}
""".trimIndent()
}

class FeatureNameDialog(project: com.intellij.openapi.project.Project) : DialogWrapper(project) {
    private val nameField = JTextField()
    private val isScreenCheckbox = JCheckBox("Is Screen", false)

    var featureName: String
        get() = nameField.text.trim()
        set(value) {
            nameField.setText(value)
        }

    var isScreen: Boolean
        get() = isScreenCheckbox.isSelected
        set(value) {
            isScreenCheckbox.isSelected = value
        }

    init {
        title = "Create Feature"
        init()
    }

    override fun createCenterPanel(): JComponent {
        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)

        val label = JLabel("Enter feature name (example: splash):")
        panel.add(label)
        panel.add(Box.createVerticalStrut(5))

        nameField.preferredSize = java.awt.Dimension(300, nameField.preferredSize.height)
        panel.add(nameField)
        panel.add(Box.createVerticalStrut(10))

        panel.add(isScreenCheckbox)

        return panel
    }

    override fun getPreferredFocusedComponent(): JComponent = nameField
}