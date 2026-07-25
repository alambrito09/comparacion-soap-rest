package com.example.rest;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * API REST simple que expone la MISMA operación que el servicio SOAP
 * (sumar dos números), pero con el estilo REST: un recurso, verbo HTTP
 * y respuesta en JSON.
 *
 * Recurso:  GET /rest/suma?a={numero}&b={numero}
 * Respuesta: JSON con el resultado y código HTTP 200,
 *            o error en JSON con código 400 si faltan datos.
 */
public class RestServer {

    private static final int PUERTO = 8081;
    private static final String RUTA = "/rest/suma";

    public static void main(String[] args) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress(PUERTO), 0);
        servidor.createContext(RUTA, new SumaHandler());
        servidor.setExecutor(null);

        servidor.start();

        System.out.println("API REST publicada en:");
        System.out.println("  http://localhost:" + PUERTO + RUTA + "?a=5&b=3");
    }

    /**
     * Atiende GET /rest/suma?a=<numero>&b=<numero>
     */
    static class SumaHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, "{\"error\":\"Metodo no permitido, use GET\"}");
                return;
            }

            Map<String, String> parametros = leerParametros(exchange.getRequestURI().getQuery());

            try {
                int a = Integer.parseInt(parametros.get("a"));
                int b = Integer.parseInt(parametros.get("b"));
                int resultado = a + b;

                String json = String.format("{\"a\":%d,\"b\":%d,\"resultado\":%d}", a, b, resultado);
                enviarJson(exchange, 200, json);
            } catch (Exception e) {
                enviarJson(exchange, 400, "{\"error\":\"Los parametros 'a' y 'b' son requeridos y deben ser numeros\"}");
            }
        }

        // Convierte el query string "a=5&b=3" en un mapa {a=5, b=3}.
        private Map<String, String> leerParametros(String query) {
            Map<String, String> mapa = new HashMap<>();
            if (query == null) {
                return mapa;
            }
            for (String par : query.split("&")) {
                String[] partes = par.split("=");
                if (partes.length == 2) {
                    mapa.put(partes[0], partes[1]);
                }
            }
            return mapa;
        }

        private void enviarJson(HttpExchange exchange, int codigo, String json) throws IOException {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(codigo, bytes.length);
            try (OutputStream salida = exchange.getResponseBody()) {
                salida.write(bytes);
            }
        }
    }
}
