package protocol;

public final class MessageCodecCheck {

    private final MessageCodec codec = new MessageCodec();

    public static void main(String[] args) throws Exception {
        MessageCodecCheck check = new MessageCodecCheck();

        check.registerMessageRoundTripsUsingCurrentServerWireFormat();
        check.moveMessageContainsExpectedRootFields();
        check.rejectsMalformedMessage();

        System.out.println("All MessageCodec checks passed.");
    }

    private void registerMessageRoundTripsUsingCurrentServerWireFormat() throws Exception {
        Message original = MessageFactory.register("Alice");

        String json = codec.encode(original);

        check(json.contains("\"type\":\"REGISTER\""),
                "JSON must contain REGISTER type");
        check(json.contains("\"name\":\"Alice\""),
                "JSON must contain Alice name");

        Message decoded = codec.decode(json);

        check(decoded.getType() == MessageType.REGISTER,
                "Decoded message type must be REGISTER");
        check("Alice".equals(decoded.text("name")),
                "Decoded player name must be Alice");
    }

    private void moveMessageContainsExpectedRootFields() throws Exception {
        Message message = MessageFactory.makeMove(true, 2, 1);

        String json = codec.encode(message);
        Message decoded = codec.decode(json);

        check(decoded.getType() == MessageType.MAKE_MOVE,
                "Decoded message type must be MAKE_MOVE");
        check(decoded.get("horizontal").asBoolean(),
                "Horizontal must be true");
        check(decoded.integer("row") == 2,
                "Row must be 2");
        check(decoded.integer("column") == 1,
                "Column must be 1");
    }

    private void rejectsMalformedMessage() throws Exception {
        expectFailure(() -> codec.decode("[]"));
        expectFailure(() -> codec.decode("{\"type\":\"NOT_A_TYPE\"}"));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expectFailure(ThrowingAction action) throws Exception {
        try {
            action.execute();
        } catch (Exception expected) {
            return;
        }

        throw new AssertionError("Expected an exception, but none was thrown");
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void execute() throws Exception;
    }
}