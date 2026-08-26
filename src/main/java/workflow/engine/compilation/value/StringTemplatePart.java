package workflow.engine.compilation.value;

public class StringTemplatePart implements TemplatePart {
    private final String text;

    public StringTemplatePart(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }

        this.text = text;
    }

    public String getText() {
        return text;
    }
}