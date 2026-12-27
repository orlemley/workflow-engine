package workflow.web.dto.space;

import java.util.UUID;

public class TransferOwnershipRequest {
    public UUID recipientUserId;

    public TransferOwnershipRequest(UUID recipientUserId) {
        this.recipientUserId = recipientUserId;
    }
}