package rxhttp.wrapper.converter;

import org.jetbrains.annotations.NotNull;
import org.simpleframework.xml.Serializer;
import org.simpleframework.xml.core.Persister;

import java.io.IOException;
import java.io.StringWriter;
import java.lang.reflect.Type;

import io.ktor.http.ContentType;
import io.ktor.http.content.OutgoingContent;
import rxhttp.wrapper.utils.BuildUtil;


/**
 * User: ljx
 * Date: 2019-11-21
 * Time: 22:19
 */
public class XmlConverter implements JvmConverter {
    private static final ContentType MEDIA_TYPE = ContentType.Companion.parse("application/xml; charset=UTF-8");

    private final Serializer serializer;
    private final boolean strict;
    private final ContentType contentType;

    private XmlConverter(Serializer serializer, boolean strict, ContentType contentType) {
        this.serializer = serializer;
        this.strict = strict;
        this.contentType = contentType;
    }

    public static XmlConverter create() {
        return create(new Persister());
    }

    public static XmlConverter create(Serializer serializer) {
        return create(serializer, MEDIA_TYPE);
    }

    public static XmlConverter create(Serializer serializer, ContentType contentType) {
        return new XmlConverter(serializer, true, contentType);
    }

    public static XmlConverter createNonStrict() {
        return createNonStrict(new Persister());
    }

    public static XmlConverter createNonStrict(Serializer serializer) {
        return createNonStrict(serializer, MEDIA_TYPE);
    }

    // Guarding public API nullability.
    public static XmlConverter createNonStrict(Serializer serializer, ContentType contentType) {
        if (serializer == null) throw new NullPointerException("serializer == null");
        return new XmlConverter(serializer, false, contentType);
    }

    @Override
    public <T> T convert(String result, Type type) throws IOException {
        if (!(type instanceof Class<?>)) {
            throw new IllegalArgumentException("type must be a Class, but it was " + type);
        }
        try {
            @SuppressWarnings("unchecked") Class<T> cls = (Class<T>) type;
            return serializer.read(cls, result, strict);
        } catch (RuntimeException | IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException(e);
        }
    }

    @Override
    public OutgoingContent convert(Object value) throws IOException {
        StringWriter output = new StringWriter();
        try {
            serializer.write(value, output);
        } catch (RuntimeException | IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException(e);
        }
        return BuildUtil.create(contentType, output.toString());
    }
}
