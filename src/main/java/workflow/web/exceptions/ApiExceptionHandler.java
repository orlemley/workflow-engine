package workflow.web.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import workflow.web.exceptions.notfound.CompiledWorkflowNotFoundException;
import workflow.web.exceptions.notfound.SpaceNotFoundException;
import workflow.web.exceptions.notfound.WorkflowNotFoundException;
import workflow.web.exceptions.notfound.WorkflowRunNotFoundException;
import workflow.web.exceptions.versionconflict.SpaceVersionConflictException;
import workflow.web.exceptions.versionconflict.WorkflowVersionConflictException;
import workflow.web.persistence.workflow.WorkflowDefinitionStorageException;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(WorkflowNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkflowNotFoundException(WorkflowNotFoundException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_NOT_FOUND", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(WorkflowVersionConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkflowVersionConflictException(WorkflowVersionConflictException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_VERSION_CONFLICT", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(WorkflowArchivedException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkflowArchivedException(WorkflowArchivedException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_ARCHIVED", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.GONE)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(CouldNotCompileException.class)
    public ResponseEntity<ApiErrorResponse> handleCouldNotCompileException(CouldNotCompileException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_COMPILATION_FAILED", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(CouldNotStartWorkflowRunException.class)
    public ResponseEntity<ApiErrorResponse> handleCouldNotStartWorkflowRunException(CouldNotStartWorkflowRunException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_RUN_COULD_NOT_START", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationException(MethodArgumentNotValidException exception) {
        Map<String, String> fieldErrors = new HashMap<>();

        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("VALIDATION_FAILED", "The request was invalid", fieldErrors);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(WorkflowDefinitionStorageException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkflowDefinitionStorageException(WorkflowDefinitionStorageException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_STORAGE_FAILED", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(WorkflowRunMissingCompiledWorkflowException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkflowRunMissingCompiledWorkflowException(WorkflowRunMissingCompiledWorkflowException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_RUN_MISSING_COMPILED_WORKFLOW", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(AuthorizationDeclinedException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthorizationDeclinedException(AuthorizationDeclinedException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("AUTHORIZATION_DECLINED", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(CompiledWorkflowNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleCompiledWorkflowNotFoundException(CompiledWorkflowNotFoundException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("COMPILED_WORKFLOW_NOT_FOUND", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(WorkflowRunNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleWorkflowRunNotFoundException(WorkflowRunNotFoundException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("WORKFLOW_RUN_NOT_FOUND", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(SpaceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleSpaceNotFoundException(SpaceNotFoundException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("SPACE_NOT_FOUND", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(SpaceVersionConflictException.class)
    public ResponseEntity<ApiErrorResponse> handleSpaceVersionConflictException(SpaceVersionConflictException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("SPACE_VERSION_CONFLICT", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(apiErrorResponse);
    }

    @ExceptionHandler(UnknownApplicationModeException.class)
    public ResponseEntity<ApiErrorResponse> handleUnknownApplicationModeException(UnknownApplicationModeException exception) {
        ApiErrorResponse apiErrorResponse = new ApiErrorResponse("UNKNOWN_APPLICATION_MODE", exception.getMessage());

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(apiErrorResponse);
    }
}