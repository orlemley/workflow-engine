package workflow.web.controllers;

import org.springframework.web.bind.annotation.*;
import workflow.web.dto.space.*;
import workflow.web.services.resources.SpaceService;

import java.util.List;

@RestController
@RequestMapping("/api/spaces")
public class SpaceController {
    private final SpaceService spaceService;

    public SpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    @GetMapping("/{spaceId}")
    public SpaceResponse getSpace(@PathVariable String spaceId) {
        return spaceService.getSpace(spaceId);
    }

    @PostMapping
    public SpaceResponse createSpace(@RequestBody CreateSpaceRequest createSpaceRequest) {
        return spaceService.createSpace(createSpaceRequest);
    }

    @PutMapping("/{spaceId}/user-roles")
    public boolean updateUserSpaceRoles(@PathVariable String spaceId, @RequestBody UpdateUserSpaceRolesRequest updateUserSpaceRolesRequest) {
        return spaceService.updateUserSpaceRoles(spaceId, updateUserSpaceRolesRequest);
    }

    @PostMapping("/{spaceId}/user-roles")
    public UserSpaceRoleIdsResponse createUserSpaceRole(@PathVariable String spaceId, @RequestBody CreateUserSpaceRoleRequest createUserSpaceRoleRequest) {
        return spaceService.createUserSpaceRole(spaceId, createUserSpaceRoleRequest);
    }

    @PostMapping("/{spaceId}/user-roles/transfer-ownership")
    public UserSpaceRoleIdsResponse transferSpaceOwnership(@PathVariable String spaceId, @RequestBody TransferOwnershipRequest transferOwnershipRequest) {
        return spaceService.transferSpaceOwnership(spaceId, transferOwnershipRequest);
    }

    @PutMapping("/{spaceId}")
    public SpaceResponse updateSpace(@PathVariable String spaceId, @RequestBody UpdateSpaceRequest updateSpaceRequest) {
        return spaceService.updateSpace(spaceId, updateSpaceRequest);
    }

    @DeleteMapping("/{spaceId}")
    public boolean deleteSpace(@PathVariable String spaceId) {
        return spaceService.deleteSpace(spaceId);
    }

    @GetMapping("/{spaceId}/user-roles")
    public List<UserSpaceRolesResponse> getSpaceRoles(@PathVariable String spaceId) {
        return spaceService.getSpaceRoles(spaceId);
    }
}