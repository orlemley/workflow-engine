package workflow.engine.task.tasks.httprequest;

public enum HttpAccessMode {
    UNRESTRICTED,
    PUBLIC_WEB_AND_ALLOWLIST,
    ALLOWLIST_ONLY,
    DISABLED
}