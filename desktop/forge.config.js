module.exports = {
  packagerConfig: {
    asar: {
      unpack: "**/*.node"
    },
    extraResource: [
      "./resources/backend",
      "./resources/java",
      "./resources/postgres"
    ]
  },

  makers: [
    {
      name: "@electron-forge/maker-squirrel",
      config: {
        name: "workflow_engine",
        authors: "Workflow Engine",
        description: "Desktop workflow design and execution engine",
        setupExe: "WorkflowEngineSetup.exe"
      }
    }
  ]
};