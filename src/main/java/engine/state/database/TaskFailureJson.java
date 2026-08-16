package engine.state.database;

import engine.execution.Retryability;
import engine.execution.TaskFailurePhase;
import engine.execution.TaskFailureType;

import java.util.Map;

public class TaskFailureJson {
    TaskFailureType type;
    TaskFailurePhase phase;
    Retryability retryability;
    String code;
    String message;
    String exceptionType;
    Map<String, Object> details;
}