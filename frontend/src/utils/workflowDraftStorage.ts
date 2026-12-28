import type {PendingWorkflowSave} from "../types/pendingWorkflowSave.ts";

export function getWorkflowDraftKey(userId: string, workflowId: string | undefined): string {
    return `pendingWorkflowSave:${encodeURIComponent(userId)}:${workflowId === undefined ? "new" : encodeURIComponent(workflowId)}`;
}

export function readWorkflowDraft(storage: Storage, userId: string, workflowId: string | undefined): PendingWorkflowSave | null {
    const json = storage.getItem(getWorkflowDraftKey(userId, workflowId));

    if (json === null) {
        return null;
    }

    try {
        const draft = JSON.parse(json);

        if (
            !draft
            || draft.userId !== userId
            || draft.workflowId !== workflowId
            || typeof draft.workflowName !== "string"
            || typeof draft.savedSnapshot !== "string"
            || !Array.isArray(draft.nodes)
            || !Array.isArray(draft.edges)
            || (workflowId === undefined ? draft.workflowVersion !== null : !Number.isSafeInteger(draft.workflowVersion) || draft.workflowVersion < 1)
        ) {
            throw new Error("Invalid workflow draft");
        }

        return draft;
    } catch {
        throw new Error("The saved workflow draft could not be read. Download or discard it to continue.");
    }
}

export function workflowDraftMatchesVersion(draft: PendingWorkflowSave, version: number | null): boolean {
    return draft.workflowVersion === version;
}