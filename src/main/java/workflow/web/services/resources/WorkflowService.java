package workflow.web.services.resources;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import workflow.engine.WorkflowEngine;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.workflow.WorkflowDefinition;
import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;
import workflow.web.dto.workflow.*;
import workflow.web.exceptions.AuthorizationDeclinedException;
import workflow.web.exceptions.CouldNotCompileException;
import workflow.web.exceptions.WorkflowArchivedException;
import workflow.web.exceptions.notfound.SpaceNotFoundException;
import workflow.web.exceptions.notfound.WorkflowNotFoundException;
import workflow.web.exceptions.versionconflict.WorkflowVersionConflictException;
import workflow.web.mappers.CompiledWorkflowMapper;
import workflow.web.mappers.WorkflowDefinitionMapper;
import workflow.web.persistence.authorization.SpacePermission;
import workflow.web.persistence.authorization.WorkflowPermission;
import workflow.web.persistence.authorization.WorkflowRole;
import workflow.web.persistence.user.UserNotFoundException;
import workflow.web.persistence.user.UserRepository;
import workflow.web.persistence.workflow.*;
import workflow.web.persistence.UpdateStatus;
import workflow.web.security.currentuser.CurrentUserProvider;
import workflow.web.services.users.AuthorizationService;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class WorkflowService {
    private final WorkflowEngine workflowEngine;
    private final WorkflowDefinitionRepository workflowDefinitionRepository;
    private final UserRepository userRepository;
    private final WorkflowDefinitionMapper workflowDefinitionMapper;
    private final CompiledWorkflowMapper compiledWorkflowMapper;
    private final AuthorizationService authorizationService;
    private final CurrentUserProvider currentUserProvider;

    public WorkflowService(WorkflowEngine workflowEngine, WorkflowDefinitionRepository workflowDefinitionRepository, UserRepository userRepository, WorkflowDefinitionMapper workflowDefinitionMapper, CompiledWorkflowMapper compiledWorkflowMapper, AuthorizationService authorizationService, CurrentUserProvider currentUserProvider) {
        if (workflowEngine == null) {
            throw new IllegalArgumentException("Workflow engine cannot be null");
        }

        if (workflowDefinitionRepository == null) {
            throw new IllegalArgumentException("Workflow definition repository cannot be null");
        }

        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
        }

        if (workflowDefinitionMapper == null) {
            throw new IllegalArgumentException("Workflow definition mapper cannot be null");
        }

        if (compiledWorkflowMapper == null) {
            throw new IllegalArgumentException("Compiled workflow mapper cannot be null");
        }

        if (authorizationService == null) {
            throw new IllegalArgumentException("Authorization service cannot be null");
        }

        if (currentUserProvider == null) {
            throw new IllegalArgumentException("Current user provider cannot be null");
        }

        this.workflowEngine = workflowEngine;
        this.workflowDefinitionRepository = workflowDefinitionRepository;
        this.userRepository = userRepository;
        this.workflowDefinitionMapper = workflowDefinitionMapper;
        this.compiledWorkflowMapper = compiledWorkflowMapper;
        this.authorizationService = authorizationService;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional
    public WorkflowResponse createWorkflow(CreateWorkflowRequest createWorkflowRequest) {
        String requestSpaceId = createWorkflowRequest.spaceId;
        String defaultSpaceId = currentUserProvider.getCurrentUser().getDefaultSpaceId();
        String resolvedSpaceId = requestSpaceId == null ? defaultSpaceId : requestSpaceId;

        if (!(authorizationService.currentUserHasSpacePermission(resolvedSpaceId, SpacePermission.CREATE_WORKFLOW))) {
            if (authorizationService.currentUserHasSpacePermission(resolvedSpaceId, SpacePermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to create workflow in this space");
            } else {
                throw new SpaceNotFoundException(resolvedSpaceId);
            }
        }

        StoredWorkflowDefinition storedWorkflowDefinition = workflowDefinitionRepository.createWorkflowDefinition(createWorkflowRequest, resolvedSpaceId);

        workflowDefinitionRepository.createUserWorkflowRole(storedWorkflowDefinition.getId(), new CreateUserWorkflowRoleRequest(currentUserProvider.getCurrentUser().getUserId(), WorkflowRole.ADMIN));

        return convertToWorkflowResponse(storedWorkflowDefinition);
    }

    public UserWorkflowRoleIdsResponse createUserWorkflowRole(String workflowId, CreateUserWorkflowRoleRequest createUserWorkflowRoleRequest) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        UUID userId = createUserWorkflowRoleRequest.userId;

        userRepository.findUserByUserId(userId).orElseThrow(() -> new UserNotFoundException("User with id '" + userId + "' does not exist"));
        workflowDefinitionRepository.findWorkflowDefinition(workflowId).orElseThrow(() -> new WorkflowNotFoundException(workflowId));

        UserWorkflowRoleIds userWorkflowRoleIds = workflowDefinitionRepository.createUserWorkflowRole(workflowId, createUserWorkflowRoleRequest);
        return convertToUserWorkflowRoleIdsResponse(userWorkflowRoleIds);
    }

    @Transactional
    public boolean updateUserWorkflowRoles(String workflowId, UpdateUserWorkflowRolesRequest updateUserWorkflowRolesRequest) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        UUID userId = updateUserWorkflowRolesRequest.userId;

        userRepository.findUserByUserIdForUpdate(userId);

        List<WorkflowRole> workflowRoles = workflowDefinitionRepository.getRolesForUserWorkflow(userId, workflowId);

        Set<WorkflowRole> existingWorkflowRoles = new HashSet<>(workflowRoles);
        Set<WorkflowRole> updateWorkflowRoles = new HashSet<>(updateUserWorkflowRolesRequest.workflowRoles);

        Set<WorkflowRole> workflowRolesToDelete =
                existingWorkflowRoles.stream()
                        .filter(role -> !(updateWorkflowRoles.contains(role)))
                        .collect(Collectors.toSet());

        Set<WorkflowRole> workflowRolesToAdd =
                updateWorkflowRoles.stream()
                        .filter(role -> !(existingWorkflowRoles.contains(role)))
                        .collect(Collectors.toSet());

        workflowDefinitionRepository.deleteUserWorkflowRoles(userId, workflowId, workflowRolesToDelete);
        workflowDefinitionRepository.addUserWorkflowRoles(userId, workflowId, workflowRolesToAdd);

        return true;
    }

    public List<WorkflowSummaryResponse> getWorkflows() {
        List<StoredWorkflowDefinition> storedWorkflowDefinitions = workflowDefinitionRepository.getAuthorizedWorkflowDefinitions(currentUserProvider.getCurrentUser().getUserId(), WorkflowPermission.READ);
        List<WorkflowSummaryResponse> workflowSummaryResponses = new ArrayList<>();

        for (StoredWorkflowDefinition storedWorkflowDefinition : storedWorkflowDefinitions) {
            WorkflowSummaryResponse workflowSummaryResponse = convertToWorkflowSummaryResponse(storedWorkflowDefinition);

            workflowSummaryResponses.add(workflowSummaryResponse);
        }

        return workflowSummaryResponses;
    }

    public WorkflowResponse getWorkflow(String workflowId) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ))) {
            throw new WorkflowNotFoundException(workflowId);
        }

        Optional<StoredWorkflowDefinition> optionalStoredWorkflowDefinition = workflowDefinitionRepository.findWorkflowDefinition(workflowId);

        if (optionalStoredWorkflowDefinition.isPresent()) {
            StoredWorkflowDefinition storedWorkflowDefinition = optionalStoredWorkflowDefinition.get();

            return convertToWorkflowResponse(storedWorkflowDefinition);
        } else {
            throw new WorkflowNotFoundException(workflowId);
        }
    }

    public WorkflowResponse saveWorkflow(String workflowId, UpdateWorkflowRequest saveWorkflowRequest) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.EDIT))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to edit this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        WorkflowUpdateResult workflowUpdateResult = workflowDefinitionRepository.updateWorkflowDefinition(workflowId, saveWorkflowRequest);

        UpdateStatus updateStatus = workflowUpdateResult.getUpdateStatus();

        switch (updateStatus) {
            case UPDATED:
                return convertToWorkflowResponse(workflowUpdateResult.getStoredWorkflowDefinition());
            case NOT_FOUND:
                throw new WorkflowNotFoundException(workflowId);
            case VERSION_CONFLICT:
                throw new WorkflowVersionConflictException(workflowId, saveWorkflowRequest.expectedVersion);
            case ARCHIVED:
                throw new WorkflowArchivedException(workflowId);
            default:
                throw new IllegalStateException("Unrecognized update status: " + updateStatus);
        }
    }

    @Transactional
    public boolean deleteWorkflow(String workflowId) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.DELETE))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to delete this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        workflowDefinitionRepository.findWorkflowDefinitionForUpdate(workflowId);

        boolean deleted = workflowDefinitionRepository.deleteWorkflowDefinition(workflowId);

        return deleted;
    }

    // Transactional just to hold the lock through the method
    @Transactional
    public CompiledWorkflowResponse compileWorkflow(String workflowId, long expectedVersion) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.COMPILE))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to compile this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        Optional<StoredWorkflowDefinition> optionalStoredWorkflowDefinition = workflowDefinitionRepository.findWorkflowDefinitionForUpdate(workflowId);

        if (optionalStoredWorkflowDefinition.isEmpty()) {
            throw new WorkflowNotFoundException(workflowId);
        }

        StoredWorkflowDefinition storedWorkflowDefinition = optionalStoredWorkflowDefinition.get();

        if (storedWorkflowDefinition.getArchiveTime() != null) {
            throw new WorkflowArchivedException(workflowId);
        }

        if (storedWorkflowDefinition.getVersion() != expectedVersion) {
            throw new WorkflowVersionConflictException(workflowId, expectedVersion);
        }

        WorkflowDefinition workflowDefinition = workflowDefinitionMapper.convertToWorkflowDefinition(storedWorkflowDefinition.getWorkflowDefinition(), workflowId);

        CompiledWorkflowSnapshot compiledWorkflowSnapshot;

        try {
            compiledWorkflowSnapshot = workflowEngine.compileAndStoreWorkflow(workflowDefinition, storedWorkflowDefinition.getName());
        } catch (Exception exception) {
            throw new CouldNotCompileException(workflowId, exception);
        }

        return compiledWorkflowMapper.convertToCompiledWorkflowResponse(compiledWorkflowSnapshot);
    }

    public List<UserWorkflowRolesResponse> getWorkflowRoles(String workflowId) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        List<UserWorkflowRoles> usersWorkflowRoles = workflowDefinitionRepository.getWorkflowRoles(workflowId);

        return usersWorkflowRoles.stream()
                .map(workflowDefinitionMapper::convertToUserWorkflowRolesResponse)
                .toList();
    }

    public List<WorkflowRole> getWorkflowRolesForUser(String workflowId, UUID userId) {
        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.MANAGE_PERMISSIONS))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to manage permissions for this workflow");
            } else {
                throw new WorkflowNotFoundException(workflowId);
            }
        }

        return workflowDefinitionRepository.getRolesForUserWorkflow(userId, workflowId);
    }

    private WorkflowResponse convertToWorkflowResponse(StoredWorkflowDefinition storedWorkflowDefinition) {
        return new WorkflowResponse(
                storedWorkflowDefinition.getId(),
                storedWorkflowDefinition.getName(),
                storedWorkflowDefinition.getVersion(),
                storedWorkflowDefinition.getCreationTime(),
                storedWorkflowDefinition.getUpdateTime(),
                storedWorkflowDefinition.getArchiveTime(),
                storedWorkflowDefinition.getWorkflowDefinition(),
                storedWorkflowDefinition.getWorkflowLayout(),
                storedWorkflowDefinition.getSpaceId()
        );
    }

    private WorkflowSummaryResponse convertToWorkflowSummaryResponse(StoredWorkflowDefinition storedWorkflowDefinition) {
        return new WorkflowSummaryResponse(
                storedWorkflowDefinition.getId(),
                storedWorkflowDefinition.getName(),
                storedWorkflowDefinition.getVersion(),
                storedWorkflowDefinition.getCreationTime(),
                storedWorkflowDefinition.getUpdateTime(),
                storedWorkflowDefinition.getArchiveTime(),
                storedWorkflowDefinition.getSpaceId()
        );
    }

    private UserWorkflowRoleIdsResponse convertToUserWorkflowRoleIdsResponse(UserWorkflowRoleIds userWorkflowRoleIds) {
        return new UserWorkflowRoleIdsResponse(
                userWorkflowRoleIds.getWorkflowId(),
                userWorkflowRoleIds.getUserId(),
                userWorkflowRoleIds.getWorkflowRole()
        );
    }
}