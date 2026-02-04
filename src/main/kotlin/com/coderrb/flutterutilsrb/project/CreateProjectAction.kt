package com.coderrb.flutterutilsrb.project

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.execution.process.ProcessOutput
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.File
import javax.swing.*

// Template repository URL - Update this with your actual GitHub repository URL
private const val TEMPLATE_REPO_URL = "https://github.com/CoderRb123/project_withmulti_ads.git"

class CreateProjectAction : AnAction("Create MultiAds Project") {
    private val logger = Logger.getInstance(CreateProjectAction::class.java)

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = true
    }

    override fun actionPerformed(e: AnActionEvent) {
        val dialog = CreateProjectDialog()
        if (dialog.showAndGet()) {
            val projectName = dialog.projectName
            val projectLocation = dialog.projectLocation
            val gitUrl = TEMPLATE_REPO_URL

            if (projectName.isBlank()) {
                Messages.showErrorDialog(
                    null as Project?,
                    "Project name cannot be empty",
                    "Error"
                )
                return
            }

            if (projectLocation.isBlank()) {
                Messages.showErrorDialog(
                    null as Project?,
                    "Project location cannot be empty",
                    "Error"
                )
                return
            }

            val projectPath = File(projectLocation, projectName)
            
            if (projectPath.exists()) {
                val result = Messages.showYesNoDialog(
                    null as Project?,
                    "Directory '$projectName' already exists. Do you want to overwrite it?",
                    "Directory Exists",
                    Messages.getQuestionIcon()
                )
                if (result != Messages.YES) {
                    return
                }
            }

            // Clone repository in background
            ApplicationManager.getApplication().executeOnPooledThread {
                cloneRepository(gitUrl, projectPath, projectName)
            }
        }
    }

    private fun cloneRepository(gitUrl: String, projectPath: File, projectName: String) {
        try {
            ApplicationManager.getApplication().invokeLater {
                Messages.showInfoMessage(
                    null as Project?,
                    "Cloning template repository...",
                    "Creating Project"
                )
            }

            logger.info("Cloning repository: $gitUrl to ${projectPath.absolutePath}")

            // Create parent directory if it doesn't exist
            projectPath.parentFile?.mkdirs()

            // Clone the repository
            val commandLine = GeneralCommandLine("git", "clone", gitUrl, projectPath.absolutePath)
            
            // Copy environment variables
            val env = System.getenv()
            env.forEach { (key, value) ->
                commandLine.withEnvironment(key, value)
            }

            val processHandler = CapturingProcessHandler(commandLine)
            val output: ProcessOutput = processHandler.runProcess(300000) // 5 minute timeout

            if (output.exitCode != 0) {
                val error = output.stderr.ifBlank { output.stdout }
                logger.error("Git clone failed: $error")
                ApplicationManager.getApplication().invokeLater {
                    Messages.showErrorDialog(
                        null as Project?,
                        "Failed to clone repository:\n$error",
                        "Clone Error"
                    )
                }
                return
            }

            logger.info("Repository cloned successfully")

            // Refresh the file system
            LocalFileSystem.getInstance().refreshAndFindFileByIoFile(projectPath)

            ApplicationManager.getApplication().invokeLater {
                // Optionally open the project
                val result = Messages.showYesNoDialog(
                    null as Project?,
                    "Project created successfully!\n\nLocation: ${projectPath.absolutePath}\n\nDo you want to open it now?",
                    "Project Created",
                    Messages.getQuestionIcon()
                )
                
                if (result == Messages.YES) {
                    openProject(projectPath)
                }
            }
        } catch (ex: Exception) {
            logger.error("Exception while cloning repository: ${ex.message}", ex)
            ApplicationManager.getApplication().invokeLater {
                Messages.showErrorDialog(
                    null as Project?,
                    "Failed to create project: ${ex.message}",
                    "Error"
                )
            }
        }
    }

    private fun openProject(projectPath: File) {
        try {
            // Use IntelliJ's project opening mechanism
            com.intellij.ide.impl.ProjectUtil.openOrImport(
                projectPath.absolutePath,
                null as com.intellij.openapi.project.Project?,
                false
            )
        } catch (ex: Exception) {
            logger.error("Failed to open project: ${ex.message}", ex)
            Messages.showErrorDialog(
                null as Project?,
                "Project created but failed to open: ${ex.message}\n\nPlease open it manually from File > Open",
                "Open Project Error"
            )
        }
    }
}

class CreateProjectDialog : DialogWrapper(null) {
    private val projectNameField = JTextField()
    private val projectLocationField = JTextField()
    private val browseButton = JButton("Browse...")

    var projectName: String
        get() = projectNameField.text.trim()
        set(value) = projectNameField.setText(value)

    var projectLocation: String
        get() = projectLocationField.text.trim()
        set(value) = projectLocationField.setText(value)

    init {
        title = "Create Flutter Project from Template"
        
        // Set default location to user's home directory
        val defaultLocation = System.getProperty("user.home")
        projectLocationField.text = defaultLocation
        
        browseButton.addActionListener {
            val fileChooser = JFileChooser()
            fileChooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            fileChooser.dialogTitle = "Select Project Location"
            
            val currentLocation = projectLocationField.text
            if (currentLocation.isNotBlank()) {
                val currentDir = File(currentLocation)
                if (currentDir.exists()) {
                    fileChooser.currentDirectory = currentDir
                }
            }
            
            if (fileChooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                projectLocationField.text = fileChooser.selectedFile.absolutePath
            }
        }
        
        init()
    }

    override fun createCenterPanel(): JComponent {
        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)

        // Project Name
        val nameLabel = JLabel("Project Name:")
        panel.add(nameLabel)
        panel.add(Box.createVerticalStrut(5))
        projectNameField.preferredSize = java.awt.Dimension(400, projectNameField.preferredSize.height)
        panel.add(projectNameField)
        panel.add(Box.createVerticalStrut(15))

        // Project Location
        val locationLabel = JLabel("Project Location:")
        panel.add(locationLabel)
        panel.add(Box.createVerticalStrut(5))
        
        val locationPanel = JPanel()
        locationPanel.layout = BoxLayout(locationPanel, BoxLayout.X_AXIS)
        projectLocationField.preferredSize = java.awt.Dimension(350, projectLocationField.preferredSize.height)
        locationPanel.add(projectLocationField)
        locationPanel.add(Box.createHorizontalStrut(5))
        locationPanel.add(browseButton)
        panel.add(locationPanel)

        return panel
    }

    override fun getPreferredFocusedComponent(): JComponent = projectNameField
}
