package workflow.engine.hash;

public final class HashFormat {
    private HashFormat() {}

    public static final int VERSION = 1;

    public static final byte OBJECT_VALUE = 1;
    public static final byte LIST_VALUE = 2;
    public static final byte LITERAL_VALUE = 3;
    public static final byte OUTPUT_REFERENCE_VALUE = 4;
    public static final byte TEMPLATE_VALUE = 5;

    public static final byte STRING_TEMPLATE_PART = 10;
    public static final byte OUTPUT_REFERENCE_TEMPLATE_PART = 11;

    public static final byte NULL_LITERAL = 20;
    public static final byte BOOLEAN_LITERAL = 21;
    public static final byte INT_LITERAL = 22;
    public static final byte NUMBER_LITERAL = 23;
    public static final byte STRING_LITERAL = 24;

    public static final byte RETRY_NONE = 30;
    public static final byte RETRY_FIXED_DELAY = 31;
    public static final byte RETRY_EXPONENTIAL_BACKOFF = 32;

    public static final byte NO_CONDITION = 40;
    public static final byte CONDITION = 41;
}