package workflow.engine.compilation;

import java.util.Map;

import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.value.LiteralValue;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.compilation.value.ObjectValue;

class CompiledTaskInputTest {
    @Test
    void storesInputRoot() {
        ObjectValue inputRoot = new ObjectValue(Map.of("text", new LiteralValue("example text")));

        CompiledTaskInput compiledInput = new CompiledTaskInput(inputRoot);

        assertSame(inputRoot, compiledInput.getInputRoot());
    }

    @Test
    void throwsIfNullRoot() {
        assertThrows(IllegalArgumentException.class, () -> new CompiledTaskInput(null));
    }
}