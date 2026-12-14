package workflow.web.persistence.space;

import workflow.web.persistence.UpdateStatus;

public class SpaceUpdateResult {
    private final Space space;
    private final UpdateStatus updateStatus;

    public SpaceUpdateResult(Space space, UpdateStatus updateStatus) {
        if (space == null && updateStatus == UpdateStatus.UPDATED) {
            throw new IllegalArgumentException("Space cannot be null when update status is UPDATED");
        }

        if (updateStatus == null) {
            throw new IllegalArgumentException("Update status cannot be null");
        }

        this.space = space;
        this.updateStatus = updateStatus;
    }

    public Space getSpace() {
        return space;
    }

    public UpdateStatus getUpdateStatus() {
        return updateStatus;
    }
}