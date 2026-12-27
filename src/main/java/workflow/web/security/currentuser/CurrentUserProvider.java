package workflow.web.security.currentuser;

import workflow.web.persistence.user.User;

public interface CurrentUserProvider {
    User getCurrentUser();
}