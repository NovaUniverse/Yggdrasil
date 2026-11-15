package net.novauniverse.yggdrasil.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Objects;

/** Type-safe accessors for validating values in Gson JSON trees. */
public final class JsonUtils {
    private JsonUtils() {
    }

    public static JsonElement requiredElement(JsonObject json, String key) {
        return requiredValue(json, key);
    }

    public static @Nullable JsonElement optionalElement(JsonObject json, String key) {
        return optionalValue(json, key);
    }

    public static String requiredString(JsonObject json, String key) {
        return requiredString(requiredValue(json, key), key);
    }

    public static @Nullable String optionalString(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredString(value, key);
    }

    public static boolean requiredBoolean(JsonObject json, String key) {
        return requiredBoolean(requiredValue(json, key), key);
    }

    public static @Nullable Boolean optionalBoolean(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredBoolean(value, key);
    }

    public static byte requiredByte(JsonObject json, String key) {
        return requiredByte(requiredValue(json, key), key);
    }

    public static @Nullable Byte optionalByte(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredByte(value, key);
    }

    public static short requiredShort(JsonObject json, String key) {
        return requiredShort(requiredValue(json, key), key);
    }

    public static @Nullable Short optionalShort(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredShort(value, key);
    }

    public static int requiredInt(JsonObject json, String key) {
        return requiredInt(requiredValue(json, key), key);
    }

    public static @Nullable Integer optionalInt(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredInt(value, key);
    }

    public static long requiredLong(JsonObject json, String key) {
        return requiredLong(requiredValue(json, key), key);
    }

    public static @Nullable Long optionalLong(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredLong(value, key);
    }

    public static float requiredFloat(JsonObject json, String key) {
        return requiredFloat(requiredValue(json, key), key);
    }

    public static @Nullable Float optionalFloat(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredFloat(value, key);
    }

    public static double requiredDouble(JsonObject json, String key) {
        return requiredDouble(requiredValue(json, key), key);
    }

    public static @Nullable Double optionalDouble(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredDouble(value, key);
    }

    public static BigInteger requiredBigInteger(JsonObject json, String key) {
        return requiredBigInteger(requiredValue(json, key), key);
    }

    public static @Nullable BigInteger optionalBigInteger(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredBigInteger(value, key);
    }

    public static BigDecimal requiredBigDecimal(JsonObject json, String key) {
        return requiredBigDecimal(requiredValue(json, key), key);
    }

    public static @Nullable BigDecimal optionalBigDecimal(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredBigDecimal(value, key);
    }

    public static JsonObject requiredObject(JsonObject json, String key) {
        return requiredObject(requiredValue(json, key), key);
    }

    public static @Nullable JsonObject optionalObject(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredObject(value, key);
    }

    public static JsonArray requiredArray(JsonObject json, String key) {
        return requiredArray(requiredValue(json, key), key);
    }

    public static @Nullable JsonArray optionalArray(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredArray(value, key);
    }

    public static JsonPrimitive requiredPrimitive(JsonObject json, String key) {
        return requiredPrimitive(requiredValue(json, key), key);
    }

    public static @Nullable JsonPrimitive optionalPrimitive(JsonObject json, String key) {
        JsonElement value = optionalValue(json, key);
        return value == null ? null : requiredPrimitive(value, key);
    }

    public static String requiredString(JsonElement value, String field) {
        JsonPrimitive primitive = requirePrimitive(value, field, "a string");
        if (!primitive.isString()) {
            throw invalid(field, "a string");
        }
        return primitive.getAsString();
    }

    public static boolean requiredBoolean(JsonElement value, String field) {
        JsonPrimitive primitive = requirePrimitive(value, field, "a boolean");
        if (!primitive.isBoolean()) {
            throw invalid(field, "a boolean");
        }
        return primitive.getAsBoolean();
    }

    public static byte requiredByte(JsonElement value, String field) {
        return (byte) rangedInteger(value, field, BigInteger.valueOf(Byte.MIN_VALUE),
                BigInteger.valueOf(Byte.MAX_VALUE), "a byte").intValue();
    }

    public static short requiredShort(JsonElement value, String field) {
        return (short) rangedInteger(value, field, BigInteger.valueOf(Short.MIN_VALUE),
                BigInteger.valueOf(Short.MAX_VALUE), "a short").intValue();
    }

    public static int requiredInt(JsonElement value, String field) {
        return rangedInteger(value, field, BigInteger.valueOf(Integer.MIN_VALUE),
                BigInteger.valueOf(Integer.MAX_VALUE), "a 32-bit integer").intValue();
    }

    public static long requiredLong(JsonElement value, String field) {
        return rangedInteger(value, field, BigInteger.valueOf(Long.MIN_VALUE),
                BigInteger.valueOf(Long.MAX_VALUE), "a 64-bit integer").longValue();
    }

    public static float requiredFloat(JsonElement value, String field) {
        float result = numericValue(value, field).floatValue();
        if (!Float.isFinite(result)) {
            throw invalid(field, "a finite number");
        }
        return result;
    }

    public static double requiredDouble(JsonElement value, String field) {
        double result = numericValue(value, field).doubleValue();
        if (!Double.isFinite(result)) {
            throw invalid(field, "a finite number");
        }
        return result;
    }

    public static BigInteger requiredBigInteger(JsonElement value, String field) {
        try {
            return numericValue(value, field).toBigIntegerExact();
        } catch (ArithmeticException exception) {
            throw invalid(field, "an integer", exception);
        }
    }

    public static BigDecimal requiredBigDecimal(JsonElement value, String field) {
        return numericValue(value, field);
    }

    public static JsonObject requiredObject(JsonElement value, String field) {
        if (value == null || !value.isJsonObject()) {
            throw invalid(field, "an object");
        }
        return value.getAsJsonObject();
    }

    public static JsonArray requiredArray(JsonElement value, String field) {
        if (value == null || !value.isJsonArray()) {
            throw invalid(field, "an array");
        }
        return value.getAsJsonArray();
    }

    public static JsonPrimitive requiredPrimitive(JsonElement value, String field) {
        if (value == null || !value.isJsonPrimitive()) {
            throw invalid(field, "a primitive value");
        }
        return value.getAsJsonPrimitive();
    }

    private static JsonElement requiredValue(JsonObject json, String key) {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(key, "key");
        JsonElement value = json.get(key);
        if (value == null || value.isJsonNull()) {
            throw invalid(key, "a value");
        }
        return value;
    }

    private static @Nullable JsonElement optionalValue(JsonObject json, String key) {
        Objects.requireNonNull(json, "json");
        Objects.requireNonNull(key, "key");
        JsonElement value = json.get(key);
        return value == null || value.isJsonNull() ? null : value;
    }

    private static JsonPrimitive requirePrimitive(JsonElement value, String field, String expected) {
        if (value == null || !value.isJsonPrimitive()) {
            throw invalid(field, expected);
        }
        return value.getAsJsonPrimitive();
    }

    private static BigDecimal numericValue(JsonElement value, String field) {
        JsonPrimitive primitive = requirePrimitive(value, field, "a number");
        if (!primitive.isNumber()) {
            throw invalid(field, "a number");
        }
        try {
            return primitive.getAsBigDecimal();
        } catch (NumberFormatException exception) {
            throw invalid(field, "a valid number", exception);
        }
    }

    private static BigInteger rangedInteger(JsonElement value, String field, BigInteger minimum,
                                            BigInteger maximum, String expected) {
        BigInteger result;
        try {
            result = numericValue(value, field).toBigIntegerExact();
        } catch (ArithmeticException exception) {
            throw invalid(field, "an integer", exception);
        }
        if (result.compareTo(minimum) < 0 || result.compareTo(maximum) > 0) {
            throw invalid(field, expected);
        }
        return result;
    }

    private static IllegalArgumentException invalid(String field, String expected) {
        return new IllegalArgumentException("JSON field '" + field + "' must be " + expected + ".");
    }

    private static IllegalArgumentException invalid(String field, String expected, Exception cause) {
        return new IllegalArgumentException("JSON field '" + field + "' must be " + expected + ".", cause);
    }
}
