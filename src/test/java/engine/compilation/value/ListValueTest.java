package engine.compilation.value;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ListValueTest {
    @Test
    void copiesInputList() {
        List<CompiledValue> valuesList = new ArrayList<>();
        valuesList.add(new LiteralValue("example text 1"));

        ListValue listValue = new ListValue(valuesList);

        valuesList.add(new LiteralValue("example text 2"));

        assertEquals(1, listValue.getValues().size());
    }

    @Test
    void returnedListIsUnmodifiable() {
        ListValue value = new ListValue(List.of(
                new LiteralValue("example text 1")
        ));

        assertThrows(UnsupportedOperationException.class, () -> value.getValues().add(new LiteralValue("example text 2")));
    }

    @Test
    void throwsIfNullList() {
        assertThrows(IllegalArgumentException.class, () -> new ListValue(null));
    }
}