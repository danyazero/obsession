package ua.danyazero.obsession.blueprint.action;

public sealed interface CodePart {

    record Text(String text) implements CodePart {

        public Text {
            if (text.isEmpty()) {
                throw new IllegalArgumentException("A text part of code is not empty");
            }
        }
    }

    record Variable(String key) implements CodePart { }
}
