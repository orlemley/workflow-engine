package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.web.dto.user.UserResponse;
import workflow.web.persistence.user.User;

@Component
public class UserMapper {
    public UserResponse convertToUserResponse(User user) {
        return new UserResponse(
                user.getUserId(),
                user.getUserName(),
                user.getUserTag(),
                user.getDefaultSpaceId()
        );
    }
}