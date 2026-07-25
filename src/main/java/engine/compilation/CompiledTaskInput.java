package engine.compilation;

import java.util.Set;
import engine.compilation.value.ObjectValue;

public class CompiledTaskInput {
    private final ObjectValue inputRoot;

    public CompiledTaskInput(ObjectValue inputRoot) {
        if (inputRoot == null) {
            throw new IllegalArgumentException("Input root cannot be null");
        }

        this.inputRoot = inputRoot;
    }

    public ObjectValue getInputRoot() {
        return inputRoot;
    }
}