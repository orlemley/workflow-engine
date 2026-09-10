import type {OutputReference} from "../types/outputReference.ts";

export class OutputReferenceCollector {
    collect(value: unknown): OutputReference[] {
        // I need to use a map instead of a set because javascript sees two identical output references as different objects,
        // unlike in Java where I use .equals() and .hashCode() for comparison
        // Here I use keys containing the task id and the output name and the map only allows one entry per key
        const outputReferences = new Map<string, OutputReference>();

        this.collectInto(value, outputReferences);

        return Array.from(outputReferences.values());
    }

    private collectInto(value: unknown, outputReferences: Map<string, OutputReference>): void {
        if (
            value === null
            || value === undefined
            || typeof value === "number"
            || typeof value === "boolean"
        ) {
            return;
        }

        if (typeof value === "string") {
            const pattern = /\{\{\s*([A-Za-z0-9_-]+)\.([A-Za-z0-9_-]+)\s*\}\}/g;

            for (const match of value.matchAll(pattern)) {
                const outputReference: OutputReference = {
                    taskId: match[1],
                    outputName: match[2],
                };

                const key = `${outputReference.taskId}.${outputReference.outputName}`;

                outputReferences.set(key, outputReference);
            }

            return;
        }

        if (Array.isArray(value)) {
            for (const nestedValue of value) {
                this.collectInto(nestedValue, outputReferences);
            }

            return;
        }

        if (typeof value === "object") {
            for (const nestedValue of Object.values(value)) {
                this.collectInto(nestedValue, outputReferences);
            }

            return;
        }

        throw new Error(`Unrecognized reference value type: ${typeof value}`);
    }
}