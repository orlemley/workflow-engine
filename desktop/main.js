const {app, BrowserWindow, dialog} = require("electron");
const {spawn} = require("child_process");
const path = require("path");
const fs = require("fs");

let backendProcess = null;
let postgresStarted = false;
let postgresDataDirectory = null;
let shutdownStarted = false;

function getJavaPath() {
    return path.join(process.resourcesPath, "java", "bin", "java.exe");
}

function getJarPath() {
    return path.join(process.resourcesPath, "backend", "workflow-engine.jar");
}

function getPostgresBin(name) {
    return path.join(process.resourcesPath, "postgres", "bin", `${name}.exe`);
}

function getDatabaseDirectory() {
    return path.join(app.getPath("userData"), "postgres-data");
}

async function initializePostgres(dataDir) {
    const versionFile = path.join(dataDir, "PG_VERSION");

    if (fs.existsSync(versionFile)) {
        return;
    }

    fs.mkdirSync(dataDir, {
        recursive: true
    });

    await runProcess(
        getPostgresBin("initdb"),
        [
            "-D",
            dataDir,
            "-U",
            "workflow_app",
            "--encoding=UTF8",
            "--auth-local=trust",
            "--auth-host=trust"
        ]
    );
}

function runProcess(executable, args, options = {}) {
    return new Promise((resolve, reject) => {
        const child = spawn(
            executable,
            args,
            {
                windowsHide: true,
                ...options
            }
        );

        let stderr = "";

        if (child.stderr) {
            child.stderr.on("data", data => {
                stderr += data.toString();
            });
        }

        child.on("error", reject);

        child.on("exit", code => {
            if (code === 0) {
                resolve();
            } else {
                reject(new Error(`${executable} exited with ${code}\n${stderr}`));
            }
        });
    });
}

async function startPostgres(dataDir, port) {
    const logFile = path.join(app.getPath("userData"), "postgres.log");

    await runProcess(
        getPostgresBin("pg_ctl"),
        [
            "start",
            "-D",
            dataDir,
            "-l",
            logFile,
            "-o",
            `-p ${port} -h 127.0.0.1`,
            "-w"
        ]
    );

    postgresStarted = true;
    postgresDataDirectory = dataDir;
}

function startBackend(databasePort) {
    backendProcess = spawn(
        getJavaPath(),
        [
            "-jar",
            getJarPath()
        ],
        {
            windowsHide: true,
            env: {
                ...process.env,
                SERVER_ADDRESS: "127.0.0.1",
                SERVER_PORT: "8080",
                SPRING_DATASOURCE_URL: `jdbc:postgresql://127.0.0.1:${databasePort}/workflow_engine`,
                SPRING_DATASOURCE_USERNAME: "workflow_app",
                SPRING_DATASOURCE_PASSWORD: "workflow_dev_password"
            }
        }
    );

    backendProcess.on("exit", code => {
        console.log(`Spring Boot exited with code ${code}`);

        backendProcess = null;
    });

    backendProcess.on("error", error => {
        console.error(error);
    });
}

function sleep(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
}

async function waitForBackend() {
    while (true) {
        try {
            const response = await fetch("http://127.0.0.1:8080/");

            if (response.ok) {
                return;
            }
        } catch {

        }

        await sleep(500);
    }
}

async function startApplication(){
    const dataDir = getDatabaseDirectory();
    const databasePort = 5433;

    await initializePostgres(dataDir);
    await startPostgres(dataDir, databasePort);
    startBackend(databasePort);
    await waitForBackend();
    createWindow();
}

function createWindow() {
    const win = new BrowserWindow(
        {
            width: 1400,
            height: 900,
            webPreferences: {
                contextIsolation: true,
                nodeIntegration: false
            }
        }
    );

    win.loadURL("http://127.0.0.1:8080/");
}

async function stopBackend() {
    if (!backendProcess) {
        return;
    }

    if (backendProcess.exitCode !== null) {
        backendProcess = null;
        return;
    }

    console.log("Stopping Spring Boot...");

    const processToStop = backendProcess;

    await new Promise(resolve => {
        const timeout = setTimeout(() => {
            console.warn("Spring Boot did not exit in time.");

            resolve();
        }, 5000);

        processToStop.once("exit", () => {
            clearTimeout(timeout);
            resolve();
        });

        processToStop.kill();
    });

    backendProcess = null;
}

async function stopPostgres() {
    if (!(postgresStarted) || !(postgresDataDirectory)) {
        return;
    }

    console.log("Stopping PostgreSQL...");

    try {
        await runProcess(
            getPostgresBin("pg_ctl"),
            [
                "stop",
                "-D",
                postgresDataDirectory,
                "-m",
                "fast",
                "-w",
                "-t",
                "30"
            ]
        );
    } catch (error) {
        console.error("Failed to stop PostgreSQL:", error);
    }

    postgresStarted = false;
}

async function shutdown() {
    if (shutdownStarted) {
        return;
    }

    shutdownStarted = true;

    console.log("Shutting down Workflow Engine...");

    try {
        await stopBackend();
    } catch (error) {
        console.error("Error stopping backend:", error);
    }

    try {
        await stopPostgres();
    } catch (error) {
        console.error("Error stopping PostgreSQL:", error);
    }

    console.log("Shutdown complete.");
}

app.whenReady().then(async () => {
    try {
        await startApplication();
    } catch (error) {
        console.error(error);

        dialog.showErrorBox("Workflow Engine failed to start", error.stack || String(error));

        await shutdown();

        app.quit();
    }
});

app.on("before-quit", event => {
    if (shutdownStarted) {
        return;
    }

    event.preventDefault();

    shutdown()
        .finally(() => {
            app.quit();
        });
});

app.on("window-all-closed", () => {
    app.quit();
});