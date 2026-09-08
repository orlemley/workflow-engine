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
        <aside>
            <h2>Tasks</h2>

            {taskTypes.map(
                (taskType) => {
                    const typeString = `${taskType.name}(${taskType.version})`

                    return (
                        <div
                            key={typeString}
                            draggable
                            onDragStart={(event) => handleDragStart(event, taskType)}
                        >
                            {taskType.name}
                        </div>
                    )
                }
            )}
        </aside>
    );
}

export default TaskPalette;