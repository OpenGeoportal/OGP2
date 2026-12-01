package org.opengeoportal.metadata;

import javax.xml.XMLConstants;
import javax.xml.transform.Templates;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import javax.xml.transform.*;
import javax.xml.transform.stream.StreamSource;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * @author cbarne02
 *         <p>
 *         Provides Transformers for transforming XML via XSLT. Compiling a stylesheet is
 *         expensive, so the compiled Templates are cached; they are thread-safe, but Transformers
 *         aren't, so every call gets a new Transformer.
 */
@Component
public class CachingTransformerProvider {
    final Logger logger = LoggerFactory.getLogger(CachingTransformerProvider.class);

    private final TransformerFactory transformerFactory = TransformerFactory.newInstance();
    private final Map<String, Templates> templatesCache = new ConcurrentHashMap<>();

    public CachingTransformerProvider() {
        // a stylesheet may not pull in a DTD from elsewhere
        transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    }

    public Transformer getTransformer(Resource stylesheetResource, String key)
            throws TransformerConfigurationException, IOException {
        Templates templates = templatesCache.get(key);
        if (templates == null) {
            templates = compile(stylesheetResource);
            templatesCache.putIfAbsent(key, templates);
        }
        return indented(templates.newTransformer());
    }

    /** A Transformer that copies its input unchanged, e.g. to write a Document as a String. */
    public Transformer getIdentityTransformer(String key)
            throws TransformerConfigurationException, IOException {
        synchronized (transformerFactory) {
            return indented(transformerFactory.newTransformer());
        }
    }

    private Templates compile(Resource xsltResource) throws IOException, TransformerConfigurationException {
        Source xslt = new StreamSource(xsltResource.getInputStream());
        // the factory isn't thread-safe, and the resolver below is specific to this stylesheet
        synchronized (transformerFactory) {
            transformerFactory.setURIResolver(new URIResolver() {
                @Override
                public Source resolve(String href, String base) throws TransformerException {
                    logger.debug(href);
                    logger.debug(base);
                    try {
                        return new StreamSource(xsltResource.createRelative(href).getInputStream());
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                    return null;
                }
            });
            return transformerFactory.newTemplates(xslt);
        }
    }

    private static Transformer indented(Transformer transformer) {
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
        return transformer;
    }
}
