const {app, BrowserWindow, dialog} = require("electron");
const {spawn} = require("child_process");
const path = require("path");
const fs = require("fs");
const job = require(path.join(__dirname, "native-job", "build", "Release", "job.node"));
const net = require("net");

job.createJob();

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

function findAvailablePort() {
    return new Promise((resolve, reject) => {
        const server = net.createServer();

        server.unref();

        server.on("error", reject);

        server.listen(0, "127.0.0.1", () => {
            const address = server.address();
            const port = address.port;

            server.close(() => {
                resolve(port);
            });
        });
    });
}

async function initializePostgres(dataDir) {
    const versionFile = path.join(dataDir, "PG_VERSION");

    if (fs.existsSync(versionFile)) {
        return false;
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

    return true;
}

async function createDatabase(port) {
    await runProcess(
        getPostgresBin("createdb"),
        [
            "-h",
            "127.0.0.1",
            "-p",
            String(port),
            "-U",
            "workflow_app",
            "workflow_engine"
        ]
    );
}

async function ensureDatabaseExists(port) {
    let output = "";

    await new Promise((resolve, reject) => {
        const child = spawn(
            getPostgresBin("psql"),
            [
                "-h",
                "127.0.0.1",
                "-p",
                String(port),
                "-U",
                "workflow_app",
                "-d",
                "postgres",
                "-tAc",
                "SELECT 1 FROM pg_database WHERE datname='workflow_engine'"
            ],
            {
                windowsHide: true
            }
        );

        job.addProcess(child.pid);

        child.stdout.on("data", data => {
            output += data.toString();
        });

        let stderr = "";

        child.stderr.on("data", data => {
            stderr += data.toString();
        });

        child.on("error", reject);

        child.on("exit", code => {
            if (code === 0) {
                resolve();
            } else {
                reject(new Error(`Failed to check database existence\n${stderr}`));
            }
        });
    });

    if (output.trim() === "1") {
        return;
    }

    await createDatabase(port);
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

        try {
            job.addProcess(child.pid);
        } catch (error) {
            child.kill();
            reject(error);
            return;
        }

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

    await new Promise((resolve, reject) => {
        const postgresProcess = spawn(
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
            ],
            {
                windowsHide: true
            }
        );

        try {
            job.addProcess(postgresProcess.pid);
        } catch (error) {
            postgresProcess.kill();
            reject(error);
            return;
        }

        let stderr = "";

        if (postgresProcess.stderr) {
            postgresProcess.stderr.on("data", data => {
                stderr += data.toString();
            });
        }

        postgresProcess.on("error", reject);

        postgresProcess.on("exit", code => {
            if (code === 0) {
                resolve();
            } else {
                reject(new Error(`PostgreSQL failed to start. pg_ctl exited with code ${code}\n${stderr}`));
            }
        });
    });

    postgresStarted = true;
    postgresDataDirectory = dataDir;
}

async function startPostgresOnAvailablePort(dataDir) {
    for (let attempt = 0; attempt < 5; attempt++) {
        const port = await findAvailablePort();

        try {
            await startPostgres(dataDir, port);
            return port;
        } catch (error) {
            if (attempt === 4) {
                throw error;
            }
        }
    }
}

function startBackend(databasePort, backendPort) {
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
                SPRING_PROFILES_ACTIVE: "desktop",
                SERVER_ADDRESS: "127.0.0.1",
                SERVER_PORT: String(backendPort),
                SPRING_DATASOURCE_URL: `jdbc:postgresql://127.0.0.1:${databasePort}/workflow_engine`,
                SPRING_DATASOURCE_USERNAME: "workflow_app",
                SPRING_DATASOURCE_PASSWORD: "workflow_dev_password"
            }
        }
    );

    job.addProcess(backendProcess.pid);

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

async function waitForBackend(backendPort, timeoutMs = 30000) {
    const deadline = Date.now() + timeoutMs;

    while (Date.now() < deadline) {
        if (!(backendProcess)) {
            throw new Error("Spring Boot terminated before becoming ready.");
        }

        if (backendProcess.exitCode !== null) {
            throw new Error(`Spring Boot terminated with exit code ${backendProcess.exitCode}.`);
        }

        try {
            const response = await fetch(
                `http://127.0.0.1:${backendPort}/actuator/health/readiness`,
                {redirect: "error"});

            if (response.ok) {
                const health = await response.json()

                if (health.status === "UP") {
                    return;
                }
            }
        } catch {

        }

        await sleep(500);
    }

    throw new Error("Spring Boot did not start within 30 seconds.");
}

async function startApplication() {
    const dataDir = getDatabaseDirectory();

    await initializePostgres(dataDir);

    const databasePort = await startPostgresOnAvailablePort(dataDir);

    await ensureDatabaseExists(databasePort);

    const backendPort = await findAvailablePort();

    startBackend(databasePort, backendPort);
    await waitForBackend(backendPort);
    createWindow(backendPort);
}

function createWindow(backendPort) {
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

    win.loadURL(`http://127.0.0.1:${backendPort}/`);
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