package org.opengeoportal.metadata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import javax.xml.parsers.DocumentBuilder;
import org.opengeoportal.utilities.OgpXmlUtils;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPathFactory;

/**
 * @author cbarne02
 *         <p>
 *         Factory for XMLParserImpl objects. The Factory injects a
 *         DocumentBuilder and an XPathFactory, since these objects are
 *         expensive (and slow) to create.
 */
@Component
public class XmlParserFactory {
    //private ApplicationContext applicationContext;

    final Logger logger = LoggerFactory.getLogger(this.getClass());

    // Neither factory is thread-safe and this bean is shared, so each parser gets its own
    // DocumentBuilder, and each thread its own XPathFactory.
    private final DocumentBuilderFactory documentBuilderFactory;
    private final ThreadLocal<XPathFactory> xpathFactory = ThreadLocal.withInitial(XPathFactory::newInstance);

    XmlParserFactory() throws ParserConfigurationException {
        documentBuilderFactory = OgpXmlUtils.newDocumentBuilderFactory();
    }

    /**
     * creates, initializes, and returns the XmlParser
     *
     * @return XmlParser
     * @throws ParserConfigurationException
     */
    public XmlParser getParser() throws ParserConfigurationException {
        logger.debug("Getting xml parser instance...");
        XmlParser parser = new XmlParserImpl();
        parser.setXPathFactory(xpathFactory.get());
        DocumentBuilder documentBuilder;
        synchronized (documentBuilderFactory) {
            documentBuilder = documentBuilderFactory.newDocumentBuilder();
        }
        parser.setDocumentBuilder(documentBuilder);
        return parser;
    }


}
