package ua.danyazero.obsession.blueprint.codec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import ua.danyazero.obsession.blueprint.Framework;
import ua.danyazero.obsession.blueprint.Unit;

public final class BlueprintCodec {

	public static final int FORMAT = 1;
	private static final JsonMapper MAPPER = BlueprintMapper.create();
	private static final JsonMapper FINGERPRINT_MAPPER = BlueprintMapper.withoutPositions();

	private BlueprintCodec() { }

	public static byte[] encode(Unit unit) {
		return (write(MAPPER, unit) + "\n").getBytes(StandardCharsets.UTF_8);
	}

	public static String fingerprint(Unit unit) {
		var bytes = write(FINGERPRINT_MAPPER, unit).getBytes(StandardCharsets.UTF_8);

		return hash(bytes);
	}

	private static String write(JsonMapper mapper, Unit unit) {
	    try {
            return mapper.writeValueAsString(new Envelope(FORMAT, Framework.VERSION, unit));
		} catch (JacksonException e) {
		    if (e.getCause() instanceof IllegalStateException refused) throw refused;

			throw new IllegalStateException("Cannot write blueprint of " + unit.qualifiedName() + ": " + e.getOriginalMessage(), e);
		}
	}
	
	public static Unit decode(byte[] bytes) {
	    try {
			var unit = unitNode(MAPPER.readTree(bytes));
			return MAPPER.treeToValue(unit, Unit.class);
		} catch (JacksonException e) {
		    throw new BlueprintFormatException(e.getOriginalMessage(), e);
		} catch (IllegalArgumentException | ClassCastException | NullPointerException e) {
		    throw new BlueprintFormatException(String.valueOf(e), e);
		}
	}

	public static String dump(Unit unit) {
        return new String(encode(unit), StandardCharsets.UTF_8);
    }

	public static String path(String qualifiedName) {
		return "META-INF/obsession/" + qualifiedName + ".json";
	}

	private static JsonNode unitNode(JsonNode tree) {
    	if (!tree.isObject()) throw new BlueprintFormatException("the file is not a blueprint");
    
    	var format = tree.path("format");
    	if (!format.isInt() || format.intValue() != FORMAT) {
    	    throw new BlueprintFormatException(
    					"built with Obsession %s (format %s), the current version is %s (format %d), rebuild the module"
    					    .formatted(tree.path("version").asString("?"), format, Framework.VERSION, FORMAT)
    		);
    	}
        var unit = tree.path("unit");
        if (!unit.isObject()) throw new BlueprintFormatException("the file has no unit");
        
		return unit;
	}

	private static String hash(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 is required by the Java platform", e);
		}
	}
}