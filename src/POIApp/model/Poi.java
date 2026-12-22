package POIApp.model;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * Data class representing POI
 * Coordinates are stored as integer scaled by 100 000
 */
public class Poi {
    private static final int MAX_NAME_LENGTH = 10;
    private static final int MAX_DESCRIPTION_LENGTH = 12;

    private final long id;
    private String name;
    private final int latitude;
    private final int longitude;
    private String description;
    private final LocalDateTime createdTime;
    private LocalDateTime updatedTime;

    /**
     * Creates POI
     * Generates P{ID} name if none is provided 
     */
    public Poi(long id, String name, int latitude, int longitude,
               String description, LocalDateTime createdTime, LocalDateTime updatedTime) {
        if (name.length() > MAX_NAME_LENGTH || description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("Name or description exceeds max length");
        }

        if (name.isBlank()) {
            this.name = "P" + id;
        } else {
            this.name = name;
        }

        this.id = id;
        this.latitude = latitude;
        this.longitude = longitude;
        this.description = description;
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getLatitude() {
        return latitude;
    }

    public int getLongitude() {
        return longitude;
    }

    public double getLatitudeDegrees() {
        return latitude / 100_000.0;
    }

    public double getLongitudeDegrees() {
        return longitude / 100_000.0;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getCreatedTime() {
        return createdTime;
    }

    public LocalDateTime getUpdatedTime() {
        return updatedTime;
    }

    /**
     * @return fixed number of bytes representing POI class in DB
     */
    public static int getSize() {
        return 3 * Long.BYTES + (MAX_NAME_LENGTH + MAX_DESCRIPTION_LENGTH) * Character.BYTES;
    }

    /**
     * @return fixed size array of bytes of serialized POI
     * AI DOKUMENTACIA 5.1
     */
    public byte[] getBytes() {
        ByteBuffer buffer = ByteBuffer.allocate(getSize());

        buffer.putLong(id);
        putString(buffer, name, MAX_NAME_LENGTH);
        putString(buffer, description, MAX_DESCRIPTION_LENGTH);
        buffer.putLong(createdTime.toInstant(ZoneOffset.UTC).toEpochMilli());
        buffer.putLong(updatedTime.toInstant(ZoneOffset.UTC).toEpochMilli());

        return buffer.array();
    }

    /**
     * @return deserialized POI from array of bytes
     * AI DOKUMENTACIA 5.1
     */
    public static Poi fromBytes(byte[] bytes, int latitude, int longitude) {
        Objects.requireNonNull(bytes);
        if (bytes.length != getSize()) {
            throw new IllegalArgumentException("Invalid record size");
        }

        ByteBuffer buffer = ByteBuffer.wrap(bytes);

        long id = buffer.getLong();
        String name = getString(buffer, MAX_NAME_LENGTH);
        String description = getString(buffer, MAX_DESCRIPTION_LENGTH);

        long createdMillis = buffer.getLong();
        long updatedMillis = buffer.getLong();

        LocalDateTime createdTime = LocalDateTime.ofEpochSecond(
                Math.floorDiv(createdMillis, 1000),
                (int) Math.floorMod(createdMillis, 1000) * 1_000_000,
                ZoneOffset.UTC
        );
        LocalDateTime updatedTime = LocalDateTime.ofEpochSecond(
                Math.floorDiv(updatedMillis, 1000),
                (int) Math.floorMod(updatedMillis, 1000) * 1_000_000,
                ZoneOffset.UTC
        );

        return new Poi(
                id, name, latitude, longitude, description,
                createdTime, updatedTime
        );
    }

    /**
     * Writes a string into buffer, unused positions are filled with null character
     * AI DOKUMENTACIA 5.1
     */
    private static void putString(ByteBuffer buffer, String value, int maxLength) {
        Objects.requireNonNull(value);
        if (value.length() > maxLength || value.indexOf('\0') >= 0) {
            throw new IllegalArgumentException(
                    "Text exceeds maximum length or contains a null character"
            );
        }

        for (int i = 0; i < maxLength; i++) {
            buffer.putChar(i < value.length() ? value.charAt(i) : '\0');
        }
    }

    /**
     * Reads string from buffer a removes tailing null characters
     * AI DOKUMENTACIA 5.1
     */
    private static String getString(ByteBuffer buffer, int maxLength) {
        char[] chars = new char[maxLength];
        for (int i = 0; i < maxLength; i++) {
            chars[i] = buffer.getChar();
        }

        int length = maxLength;
        while (length > 0 && chars[length - 1] == '\0') {
            length--;
        }

        return new String(chars, 0, length);
    }

    @Override
    public String toString() {
        return "Poi{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", latitude=" + latitude +
                ", longitude=" + longitude +
                ", description='" + description + '\'' +
                ", createdTime=" + createdTime +
                ", updatedTime=" + updatedTime +
                '}';
    }
}
