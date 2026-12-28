package workflow.web.controllers;

import org.springframework.web.bind.annotation.*;
import workflow.web.dto.user.UserResponse;
import workflow.web.services.users.UserService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserResponse getCurrentUser() {
        return userService.getCurrentUser();
    }

    @GetMapping("/{userId}")
    public UserResponse getUser(@PathVariable UUID userId) {
        return userService.getUser(userId);
    }

    @GetMapping("/search")
    public List<UserResponse> searchUsersByNameAndTag(@RequestParam("q") String query) {
        return userService.searchUsersByNameAndTag(query);
    }
}