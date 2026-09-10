import {useState} from "react";
import type {TaskDefinitionDto} from "../types/taskDefinitionDto";
import type {TaskTypeResponse} from "../types/taskTypeResponse";

type OutputReferencePickerProps = {
    currentTaskId: string;
    tasks: TaskDefinitionDto[];
    taskTypeResponses: TaskTypeResponse[];
    onInsert: (reference: string) => void;
    onCancel: () => void;
};

export default function OutputReferencePicker({currentTaskId, tasks, taskTypeResponses, onInsert, onCancel,}: OutputReferencePickerProps) {
    const [sourceTaskId, setSourceTaskId] = useState("");
    const [outputName, setOutputName] = useState("");

    const availableTasks = tasks.filter(
        (task) => task.id !== currentTaskId
    );

    const sourceTask = availableTasks.find(
        (task) => task.id === sourceTaskId
    );

    const sourceTaskTypeResponse = sourceTask
        ? taskTypeResponses.find(
            (response) =>
                response.taskType.name === sourceTask.type.name
                && response.taskType.version === sourceTask.type.version
        ) : undefined;

    const outputs = Object.entries(sourceTaskTypeResponse?.outputSchema.fields ?? {});

    const validFormatIdentifier = /^[A-Za-z0-9_-]+$/;

    const selectedOutput = outputs.find(
        ([name]) => name === outputName
    );

    const canInsert = Boolean(
        sourceTask
        && validFormatIdentifier.test(sourceTask.id)
        && selectedOutput
        && validFormatIdentifier.test(outputName)
    );

    const outputReferenceString = canInsert ? `{{${sourceTaskId}.${outputName}}}` : "";

    return (
        <fieldset className="output-reference-picker">
            <legend>Insert output reference</legend>

            <label>
                Task
                <select
                    value={sourceTaskId}
                    onChange={(event) => {
                        setSourceTaskId(event.target.value);
                        setOutputName("");
                    }}
                >
                    <option value="">Choose a task</option>

                    {availableTasks.map(
                        (task) => (
                            <option
                                key={task.id}
                                value={task.id}
                                disabled={!(validFormatIdentifier.test(task.id))}
                            >
                                {task.type.name} · {task.id}
                            </option>
                        )
                    )}
                </select>
            </label>

            <label>
                Output
                <select
                    value={outputName}
                    /* You shouldn't be able to choose an output without choosing a source task first */
                    /* Source task id is a blank string by default and on the Choose a task option, so it's falsy if one isn't chosen */
                    disabled={!(sourceTaskTypeResponse)}
                    onChange={(event) => setOutputName(event.target.value)}
                >
                    <option value="">Choose an output</option>

                    {outputs.map(
                        ([name, schema]) => (
                            <option
                                key={name}
                                value={name}
                                disabled={!(validFormatIdentifier.test(name))}
                            >
                                {name} ({schema.type})
                            </option>
                        )
                    )}
                </select>
            </label>

            {availableTasks.length === 0 ? <p>Add another task to reference its outputs.</p> : null}

            {(sourceTask && !(sourceTaskTypeResponse)) ? <p>Output schema is unavailable for this task.</p> : null}

            {(sourceTaskTypeResponse && outputs.length === 0) ? <p>This task's type has no outputs.</p>: null}

            {outputReferenceString ? <p>Reference: <code>{outputReferenceString}</code></p> : null}

            <button type="button" onClick={onCancel}>
                Cancel
            </button>

            <button
                type="button"
                disabled={!(canInsert)}
                onClick={() => {
                    if (canInsert) {
                        onInsert(outputReferenceString);
                    }
                }}
            >
                Insert
            </button>
        </fieldset>
    );
}