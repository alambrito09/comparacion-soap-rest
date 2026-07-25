package com.example.soap;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Servidor SOAP simple, escrito "a mano" (sin frameworks como Spring o
 * JAX-WS) para poder correr con solo el JDK, sin dependencias externas.
 *
 * El contrato completo también existe como archivo independiente en
 * wsdl/servicio.wsdl (para consultarlo y entregarlo como parte del
 * proyecto), pero el servidor lo tiene además copiado aquí mismo como
 * texto (constante WSDL_XML). Así, sin importar desde qué carpeta se
 * ejecute el programa (IntelliJ, terminal, etc.), siempre encuentra el
 * contrato y nunca falla por no ubicar el archivo.
 *
 * Operación expuesta: sumar(a, b) -> resultado
 */
public class SoapServer {

    // Puerto donde se publica el servicio SOAP.
    private static final int PUERTO = 8090;
    // Ruta del endpoint. Debe coincidir con soap:address del WSDL.
    private static final String RUTA = "/soap/suma";

    // Contenido del contrato WSDL (idéntico a wsdl/servicio.wsdl),
    // guardado como texto dentro del propio programa.
    private static final String WSDL_XML = """
        <?xml version="1.0" encoding="UTF-8"?>
        <definitions name="ServicioSuma"
            targetNamespace="http://example.com/suma"
            xmlns="http://schemas.xmlsoap.org/wsdl/"
            xmlns:tns="http://example.com/suma"
            xmlns:xsd="http://www.w3.org/2001/XMLSchema"
            xmlns:soap="http://schemas.xmlsoap.org/wsdl/soap/">

            <types>
                <xsd:schema targetNamespace="http://example.com/suma">
                    <xsd:element name="SumaRequest">
                        <xsd:complexType>
                            <xsd:sequence>
                                <xsd:element name="a" type="xsd:int"/>
                                <xsd:element name="b" type="xsd:int"/>
                            </xsd:sequence>
                        </xsd:complexType>
                    </xsd:element>
                    <xsd:element name="SumaResponse">
                        <xsd:complexType>
                            <xsd:sequence>
                                <xsd:element name="resultado" type="xsd:int"/>
                            </xsd:sequence>
                        </xsd:complexType>
                    </xsd:element>
                </xsd:schema>
            </types>

            <message name="SumaRequestMessage">
                <part name="parameters" element="tns:SumaRequest"/>
            </message>
            <message name="SumaResponseMessage">
                <part name="parameters" element="tns:SumaResponse"/>
            </message>

            <portType name="ServicioSumaPortType">
                <operation name="sumar">
                    <input message="tns:SumaRequestMessage"/>
                    <output message="tns:SumaResponseMessage"/>
                </operation>
            </portType>

            <binding name="ServicioSumaBinding" type="tns:ServicioSumaPortType">
                <soap:binding transport="http://schemas.xmlsoap.org/soap/http" style="document"/>
                <operation name="sumar">
                    <soap:operation soapAction="http://example.com/suma/sumar"/>
                    <input>
                        <soap:body use="literal"/>
                    </input>
                    <output>
                        <soap:body use="literal"/>
                    </output>
                </operation>
            </binding>

            <service name="ServicioSuma">
                <port name="ServicioSumaPort" binding="tns:ServicioSumaBinding">
                    <soap:address location="http://localhost:8090/soap/suma"/>
                </port>
            </service>
        </definitions>
        """;

    public static void main(String[] args) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress(PUERTO), 0);
        servidor.createContext(RUTA, new SumaHandler());
        servidor.setExecutor(null); // usa el executor por defecto del JDK

        servidor.start();

        System.out.println("Servicio SOAP publicado en:");
        System.out.println("  http://localhost:" + PUERTO + RUTA);
        System.out.println("WSDL (contrato) disponible en:");
        System.out.println("  http://localhost:" + PUERTO + RUTA + "?wsdl");
    }

    /**
     * Atiende las peticiones HTTP que llegan al endpoint SOAP.
     *  - GET  /soap/suma?wsdl  -> devuelve el contrato WSDL.
     *  - POST /soap/suma       -> recibe un "sobre" SOAP, suma y responde.
     */
    static class SumaHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String metodo = exchange.getRequestMethod();
            String query = exchange.getRequestURI().getQuery();

            if ("GET".equalsIgnoreCase(metodo) && query != null && query.contains("wsdl")) {
                enviarRespuesta(exchange, 200, "text/xml", WSDL_XML);
                return;
            }

            if ("POST".equalsIgnoreCase(metodo)) {
                responderSuma(exchange);
                return;
            }

            enviarRespuesta(exchange, 405, "text/plain", "Metodo no permitido");
        }

        // Lee el sobre SOAP (XML) que llega en el cuerpo de la petición,
        // saca los valores de <a> y <b>, calcula la suma y arma el sobre
        // SOAP de respuesta.
        private void responderSuma(HttpExchange exchange) throws IOException {
            try {
                Document documento = leerXml(exchange.getRequestBody());

                int a = Integer.parseInt(textoDeEtiqueta(documento, "a"));
                int b = Integer.parseInt(textoDeEtiqueta(documento, "b"));
                int resultado = a + b;

                String respuestaXml =
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
                    "xmlns:tns=\"http://example.com/suma\">\n" +
                    "  <soapenv:Body>\n" +
                    "    <tns:SumaResponse>\n" +
                    "      <resultado>" + resultado + "</resultado>\n" +
                    "    </tns:SumaResponse>\n" +
                    "  </soapenv:Body>\n" +
                    "</soapenv:Envelope>";

                enviarRespuesta(exchange, 200, "text/xml", respuestaXml);
            } catch (Exception e) {
                enviarRespuesta(exchange, 400, "text/xml", construirSoapFault(e.getMessage()));
            }
        }

        private Document leerXml(InputStream cuerpoPeticion) throws Exception {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            DocumentBuilder constructor = fabrica.newDocumentBuilder();
            return constructor.parse(cuerpoPeticion);
        }

        private String textoDeEtiqueta(Document documento, String etiqueta) {
            NodeList nodos = documento.getElementsByTagName(etiqueta);
            if (nodos.getLength() == 0) {
                throw new IllegalArgumentException("Falta el campo <" + etiqueta + "> en la petición");
            }
            return nodos.item(0).getTextContent();
        }

        // En SOAP, los errores se devuelven como un <soapenv:Fault>
        // dentro de un sobre SOAP normal (no como texto plano).
        private String construirSoapFault(String mensaje) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">\n" +
                "  <soapenv:Body>\n" +
                "    <soapenv:Fault>\n" +
                "      <faultcode>Client</faultcode>\n" +
                "      <faultstring>" + mensaje + "</faultstring>\n" +
                "    </soapenv:Fault>\n" +
                "  </soapenv:Body>\n" +
                "</soapenv:Envelope>";
        }

        private void enviarRespuesta(HttpExchange exchange, int codigo, String tipoContenido, String cuerpo) throws IOException {
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", tipoContenido + "; charset=UTF-8");
            exchange.sendResponseHeaders(codigo, bytes.length);
            try (OutputStream salida = exchange.getResponseBody()) {
                salida.write(bytes);
            }
        }
    }
}
