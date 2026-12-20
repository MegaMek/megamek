/*
 * Portions of this file are derived from work by Federico Dossena
 * Copyright (C) 2015-2018 Federico Dossena
 *
 * Originally licensed under the GNU Lesser General Public License v2.1 or later.
 * Relicensed under the GNU General Public License v3 or later as permitted.
 *
 * Original repository: https://github.com/adolfintel/WaifUPnP
 *
 * Copyright (C) 2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License, version 3
 * or (at your option) any later version.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */

package megamek.common.net.upnp;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import megamek.logging.MMLogger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Represents a UPnP internet gateway discovered on the local network.
 */
class Gateway {

    private static final MMLogger LOGGER = MMLogger.create(Gateway.class);
    private static final int HTTP_TIMEOUT_MILLIS = 3_000;
    private static final int MAX_XML_BYTES = 1_048_576;
    private static final String WAN_SERVICE_PATTERN =
          "(?i)urn:schemas-upnp-org:service:WAN(?:IP|PPP)Connection:\\d+";

    private final Inet4Address localAddress;
    private final InetAddress routerAddress;
    private final String serviceType;
    private final URI controlUri;

    Gateway(byte[] response, Inet4Address localAddress, InetAddress routerAddress)
          throws IOException, ParserConfigurationException, SAXException, URISyntaxException {
        this.localAddress = localAddress;
        this.routerAddress = routerAddress;

        URI descriptionUri = parseDescriptionUri(response, routerAddress);
        Document description = parseXml(readHttp(descriptionUri));
        String discoveredServiceType = null;
        String discoveredControlUrl = null;
        NodeList elements = description.getElementsByTagName("*");
        for (int i = 0; i < elements.getLength(); i++) {
            Node service = elements.item(i);
            if (!"service".equals(localName(service))) {
                continue;
            }
            String candidateType = childText(service, "serviceType");
            String candidateControlUrl = childText(service, "controlURL");
            if ((candidateType != null) && candidateType.matches(WAN_SERVICE_PATTERN)
                  && (candidateControlUrl != null) && !candidateControlUrl.isBlank()) {
                discoveredServiceType = candidateType;
                discoveredControlUrl = candidateControlUrl;
                break;
            }
        }
        if (discoveredServiceType == null) {
            throw new IOException("Gateway does not advertise a supported WAN connection service");
        }

        URI resolvedControlUri = descriptionUri.resolve(discoveredControlUrl.trim());
        validateRouterUri(resolvedControlUri, routerAddress);
        serviceType = discoveredServiceType;
        controlUri = resolvedControlUri;
    }

    private static URI parseDescriptionUri(byte[] response, InetAddress routerAddress) throws IOException,
          URISyntaxException {
        String headers = new String(response, StandardCharsets.US_ASCII);
        StringTokenizer lines = new StringTokenizer(headers, "\r\n");
        if (!lines.hasMoreTokens() || !lines.nextToken().matches("HTTP/1\\.[01] 200(?: .*)?")) {
            throw new IOException("Invalid UPnP discovery response");
        }
        URI location = null;
        while (lines.hasMoreTokens()) {
            String line = lines.nextToken();
            int separator = line.indexOf(':');
            if (separator <= 0) {
                continue;
            }
            if ("location".equalsIgnoreCase(line.substring(0, separator).trim())) {
                location = new URI(line.substring(separator + 1).trim());
                break;
            }
        }
        if (location == null) {
            throw new IOException("UPnP discovery response has no location");
        }
        validateRouterUri(location, routerAddress);
        return location;
    }

    private static void validateRouterUri(URI uri, InetAddress routerAddress) throws IOException {
        if (!"http".equalsIgnoreCase(uri.getScheme())
              || uri.getHost() == null
              || !uri.getHost().equalsIgnoreCase(routerAddress.getHostAddress())
              || uri.getUserInfo() != null
              || uri.getFragment() != null
              || uri.getPort() > 65_535) {
            throw new IOException("UPnP URL is not an HTTP endpoint on the discovered gateway");
        }
    }

    private static String childText(Node parent, String localName) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (localName.equals(localName(child))) {
                return child.getTextContent();
            }
        }
        return null;
    }

    private static String localName(Node node) {
        String name = node.getLocalName() == null ? node.getNodeName() : node.getLocalName();
        int separator = name.indexOf(':');
        return separator >= 0 ? name.substring(separator + 1) : name;
    }

    private static byte[] readHttp(URI uri) throws IOException {
        HttpURLConnection connection = openConnection(uri);
        try {
            int status = connection.getResponseCode();
            if ((status < HttpURLConnection.HTTP_OK) || (status >= HttpURLConnection.HTTP_MULT_CHOICE)) {
                throw new IOException("UPnP gateway returned HTTP status " + status);
            }
            try (InputStream input = connection.getInputStream()) {
                return readLimited(input);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection openConnection(URI uri) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
        connection.setConnectTimeout(HTTP_TIMEOUT_MILLIS);
        connection.setReadTimeout(HTTP_TIMEOUT_MILLIS);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        return connection;
    }

    private static byte[] readLimited(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8_192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_XML_BYTES) {
                throw new IOException("UPnP response exceeds the maximum permitted size");
            }
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private static Document parseXml(byte[] xml) throws IOException, ParserConfigurationException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(new ByteArrayInputStream(xml));
    }

    private Map<String, String> command(String action, Map<String, String> parameters)
          throws IOException, ParserConfigurationException, SAXException {
        StringBuilder soap = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
              .append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" ")
              .append("s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">")
              .append("<s:Body><u:").append(action).append(" xmlns:u=\"")
              .append(escapeXmlAttribute(serviceType)).append("\">");
        for (Map.Entry<String, String> parameter : parameters.entrySet()) {
            soap.append('<').append(parameter.getKey()).append('>')
                  .append(escapeXmlText(parameter.getValue()))
                  .append("</").append(parameter.getKey()).append('>');
        }
        soap.append("</u:").append(action).append("></s:Body></s:Envelope>");
        byte[] request = soap.toString().getBytes(StandardCharsets.UTF_8);

        HttpURLConnection connection = openConnection(controlUri);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setFixedLengthStreamingMode(request.length);
        connection.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        connection.setRequestProperty("SOAPAction", "\"" + serviceType + "#" + action + "\"");
        connection.setRequestProperty("Connection", "close");
        try {
            try (var output = connection.getOutputStream()) {
                output.write(request);
            }
            int status = connection.getResponseCode();
            if ((status < HttpURLConnection.HTTP_OK) || (status >= HttpURLConnection.HTTP_MULT_CHOICE)) {
                throw new IOException("UPnP gateway returned HTTP status " + status);
            }
            try (InputStream input = connection.getInputStream()) {
                return extractValues(parseXml(readLimited(input)));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static Map<String, String> extractValues(Document document) {
        Map<String, String> values = new HashMap<>();
        NodeList elements = document.getElementsByTagName("*");
        for (int i = 0; i < elements.getLength(); i++) {
            Element element = (Element) elements.item(i);
            if (!hasElementChild(element)) {
                values.put(localName(element), element.getTextContent().trim());
            }
        }
        return values;
    }

    private static boolean hasElementChild(Element element) {
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i) instanceof Element) {
                return true;
            }
        }
        return false;
    }

    private static String escapeXmlText(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String escapeXmlAttribute(String value) {
        return escapeXmlText(value).replace("\"", "&quot;").replace("'", "&apos;");
    }

    String getGatewayIP() {
        return routerAddress.getHostAddress();
    }

    String getLocalIP() {
        return localAddress.getHostAddress();
    }

    String getExternalIP() {
        try {
            return command("GetExternalIPAddress", Map.of()).get("NewExternalIPAddress");
        } catch (IOException | ParserConfigurationException | SAXException exception) {
            LOGGER.debug("Could not retrieve the gateway's external IP address", exception);
            return null;
        }
    }

    boolean openPort(int port, boolean udp) {
        validatePort(port);
        Map<String, String> parameters = new HashMap<>();
        parameters.put("NewRemoteHost", "");
        parameters.put("NewProtocol", udp ? "UDP" : "TCP");
        parameters.put("NewInternalClient", localAddress.getHostAddress());
        parameters.put("NewExternalPort", Integer.toString(port));
        parameters.put("NewInternalPort", Integer.toString(port));
        parameters.put("NewEnabled", "1");
        parameters.put("NewPortMappingDescription", "MegaMek");
        parameters.put("NewLeaseDuration", "0");
        try {
            return command("AddPortMapping", parameters).get("errorCode") == null;
        } catch (IOException | ParserConfigurationException | SAXException exception) {
            LOGGER.warn("Could not create UPnP port mapping for port {}", port, exception);
            return false;
        }
    }

    boolean closePort(int port, boolean udp) {
        validatePort(port);
        Map<String, String> parameters = Map.of(
              "NewRemoteHost", "",
              "NewProtocol", udp ? "UDP" : "TCP",
              "NewExternalPort", Integer.toString(port));
        try {
            return command("DeletePortMapping", parameters).get("errorCode") == null;
        } catch (IOException | ParserConfigurationException | SAXException exception) {
            LOGGER.warn("Could not remove UPnP port mapping for port {}", port, exception);
            return false;
        }
    }

    boolean isMapped(int port, boolean udp) {
        return getPortMapping(port, udp).containsKey("NewInternalPort");
    }

    boolean isMappedToLocalClient(int port, boolean udp) {
        Map<String, String> mapping = getPortMapping(port, udp);
        return localAddress.getHostAddress().equals(mapping.get("NewInternalClient"))
              && Integer.toString(port).equals(mapping.get("NewInternalPort"));
    }

    private Map<String, String> getPortMapping(int port, boolean udp) {
        validatePort(port);
        Map<String, String> parameters = Map.of(
              "NewRemoteHost", "",
              "NewProtocol", udp ? "UDP" : "TCP",
              "NewExternalPort", Integer.toString(port));
        try {
            Map<String, String> result = command("GetSpecificPortMappingEntry", parameters);
            return result.get("errorCode") == null ? result : Map.of();
        } catch (IOException | ParserConfigurationException | SAXException exception) {
            LOGGER.debug("Could not check UPnP port mapping for port {}", port, exception);
            return Map.of();
        }
    }

    private static void validatePort(int port) {
        if ((port < 0) || (port > 65_535)) {
            throw new IllegalArgumentException("Invalid port: " + port);
        }
    }
}
