import type {TaskTypeDto} from "../types/taskTypeDto.ts";

type TaskPaletteProps = {
    taskTypes: TaskTypeDto[];
};

function TaskPalette({ taskTypes }: TaskPaletteProps) {
    function handleDragStart(event: React.DragEvent<HTMLDivElement>, taskType: TaskTypeDto) {
        event.dataTransfer.setData(
            "application/workflow-task",
            JSON.stringify(taskType)
        );

        event.dataTransfer.effectAllowed = "move";
    }

    return (
        <aside className="task-palette">
            <h2 className="task-palette-header">Tasks</h2>

            <div className="task-palette-list">
                {taskTypes.map(
                    (taskType) => {
                        const typeString = `${taskType.name}(${taskType.version})`

                        return (
                            <div className="task-palette-item"
                                key={typeString}
                                draggable
                                onDragStart={(event) => handleDragStart(event, taskType)}
                            >
                                {taskType.name}
                            </div>
                        )
                    }
                )}
            </div>
        </aside>
    );
}

export default TaskPalette;