package rxhttp.wrapper.converter;

import com.google.protobuf.ExtensionRegistryLite;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageLite;
import com.google.protobuf.Parser;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Type;

import io.ktor.http.ContentType;
import io.ktor.http.content.OutgoingContent;
import rxhttp.wrapper.utils.BuildUtil;


/**
 * User: ljx
 * Date: 2019-11-24
 * Time: 14:53
 */
public class ProtoConverter implements BinaryConverter {

    private final ExtensionRegistryLite registry;
    private final ContentType contentType;

    public ProtoConverter() {
        this(null);
    }

    public ProtoConverter(ExtensionRegistryLite registry) {
        this(registry, ContentType.Companion.parse("application/x-protobuf"));
    }

    public ProtoConverter(ExtensionRegistryLite registry, ContentType contentType) {
        this.registry = registry;
        this.contentType = contentType;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T convert(byte[] bytes, Type type) {
        if (!(type instanceof Class<?>) || !MessageLite.class.isAssignableFrom((Class<?>) type)) {
            throw new IllegalArgumentException("type must be MessageLite.class, but it was " + type);
        }
        Parser<MessageLite> parser = getParser((Class<?>) type);
        try {
            return (T) (registry == null ? parser.parseFrom(bytes) : parser.parseFrom(bytes, registry));
        } catch (InvalidProtocolBufferException e) {
            throw new IllegalArgumentException(e);
        }
    }

    @Override
    public OutgoingContent convert(Object value) throws IOException {
        if (!(value instanceof MessageLite)) {
            throw new IllegalArgumentException("Expected a MessageLite request body");
        }
        byte[] bytes = ((MessageLite) value).toByteArray();
        return BuildUtil.create(contentType, bytes, 0, bytes.length);
    }

    private static Parser<MessageLite> getParser(Class<?> c) {
        Parser<MessageLite> parser;
        try {
            Method method = c.getDeclaredMethod("parser");
            //noinspection unchecked
            parser = (Parser<MessageLite>) method.invoke(null);
        } catch (InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        } catch (NoSuchMethodException | IllegalAccessException ignored) {
            // If the method is missing, fall back to original static field for pre-3.0 support.
            try {
                Field field = c.getDeclaredField("PARSER");
                //noinspection unchecked
                parser = (Parser<MessageLite>) field.get(null);
            } catch (NoSuchFieldException | IllegalAccessException e) {
                throw new IllegalArgumentException("Found a protobuf message but "
                    + c.getName()
                    + " had no parser() method or PARSER field.");
            }
        }
        return parser;
    }
}
