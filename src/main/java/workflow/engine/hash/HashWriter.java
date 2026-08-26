package workflow.engine.hash;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class HashWriter {
    private final MessageDigest digest;

    public HashWriter(MessageDigest digest) {
        this.digest = digest;
    }

    public void putByte(int value) {
        digest.update((byte) value);
    }

    public void putInt(int value) {
        ByteBuffer buffer = ByteBuffer.allocate(4);

        buffer.putInt(value);

        digest.update(buffer.array());
    }

    public void putLong(long value) {
        ByteBuffer buffer = ByteBuffer.allocate(8);

        buffer.putLong(value);

        digest.update(buffer.array());
    }

    public void putString(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);

        putInt(bytes.length);

        digest.update(bytes);
    }
}