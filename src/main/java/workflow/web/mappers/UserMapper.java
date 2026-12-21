package workflow.web.mappers;

import workflow.web.dto.user.UserResponse;
import workflow.web.persistence.user.User;

public class UserMapper {
    public UserResponse convertToUserResponse(User user) {
        return new UserResponse(
                user.getUserId(),
                user.getUserName(),
                user.getDefaultSpaceId()
        );
    }
}