# Comparación SOAP vs REST — Servicio de Suma

Proyecto académico que implementa **la misma operación** (sumar dos números
enteros) usando dos estilos de servicio distintos: **SOAP** (con su
contrato WSDL) y **REST** (con JSON).

## Operación elegida

`sumar(a, b) -> resultado`

Se eligió una suma simple porque permite ver claramente la diferencia
entre ambos estilos sin distraerse con reglas de negocio complejas.

---

## 1. Requisitos

- **Java 11 o superior** (se probó con Java 21, funciona igual desde Java 11).
- **Maven** (opcional, solo para tener el `pom.xml` como estructura estándar).
- No se necesita **ninguna librería externa**: ambos servicios están hechos
  únicamente con clases que ya vienen incluidas en el JDK
  (`com.sun.net.httpserver`, `javax.xml.parsers`, `org.w3c.dom`).
  Esto significa que el proyecto compila y corre **sin conexión a internet**
  y sin depender de versiones de Maven Central.

## 2. Estructura del proyecto

```
comparacion-soap-rest/
├── README.md
├── .gitignore
├── pom.xml
├── src/main/java/com/example/
│   ├── soap/
│   │   └── SoapServer.java     -> Servidor SOAP (puerto 8090)
│   └── rest/
│       └── RestServer.java     -> Servidor REST (puerto 8081)
└── wsdl/
    └── servicio.wsdl           -> Contrato SOAP (Contract First)
```

## 3. Cómo ejecutar el proyecto

El WSDL está copiado como texto dentro de `SoapServer.java` (además de
existir como archivo en `wsdl/servicio.wsdl` para referencia), así que
el servidor **funciona sin importar desde qué carpeta lo ejecutes**
(terminal, IntelliJ, Eclipse, etc.) — no depende de un "working
directory" específico.

### Compilar

```bash
javac -d target/classes src/main/java/com/example/soap/SoapServer.java src/main/java/com/example/rest/RestServer.java
```

### Ejecutar el servicio SOAP (puerto 8090)

```bash
java -cp target/classes com.example.soap.SoapServer
```

### Ejecutar la API REST (puerto 8081), en otra terminal

```bash
java -cp target/classes com.example.rest.RestServer
```

Ambos servidores pueden correr **al mismo tiempo** porque usan puertos
distintos.

---

## 4. Cómo consumir el servicio SOAP

El contrato (WSDL) se ve en:
`http://localhost:8090/soap/suma?wsdl`

### Explicación rápida del WSDL (`wsdl/servicio.wsdl`)

| Elemento | ¿Qué hace? |
|---|---|
| `types` | Define la **estructura de los datos**: qué campos trae la petición (`a`, `b`) y la respuesta (`resultado`). |
| `message` | Envuelve cada elemento de `types` y le da nombre de mensaje de entrada o salida. |
| `portType` | Es como una **interfaz**: declara la operación `sumar` y qué mensaje entra/sale, sin hablar todavía de protocolo. |
| `binding` | Dice **cómo** se transportan esos mensajes (SOAP sobre HTTP, estilo `document`, uso `literal`). |
| `service` | Da la **URL real** donde está publicado el servicio. |

### Probar con `curl`

```bash
curl -X POST http://localhost:8090/soap/suma \
  -H "Content-Type: text/xml" \
  -d '<?xml version="1.0" encoding="UTF-8"?>
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tns="http://example.com/suma">
  <soapenv:Body>
    <tns:SumaRequest>
      <a>5</a>
      <b>3</b>
    </tns:SumaRequest>
  </soapenv:Body>
</soapenv:Envelope>'
```

**Respuesta:**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:tns="http://example.com/suma">
  <soapenv:Body>
    <tns:SumaResponse>
      <resultado>8</resultado>
    </tns:SumaResponse>
  </soapenv:Body>
</soapenv:Envelope>
```

También se puede probar con **SoapUI** o **Postman**, importando el
WSDL desde `http://localhost:8090/soap/suma?wsdl`.

---

## 5. Cómo consumir la API REST

**Recurso:** `GET /rest/suma?a={numero}&b={numero}`

### Probar con `curl`

```bash
curl "http://localhost:8081/rest/suma?a=5&b=3"
```

**Respuesta (HTTP 200):**

```json
{"a":5,"b":3,"resultado":8}
```

### Ejemplo de error (falta un parámetro)

```bash
curl -i "http://localhost:8081/rest/suma?a=5"
```

**Respuesta (HTTP 400):**

```json
{"error":"Los parametros 'a' y 'b' son requeridos y deben ser numeros"}
```

---

## 6. Evidencia de las pruebas

> evidencias del rest 
> ![img.png](img.png) 
>
> 
> evidencias del curl 
> ![img_1.png](img_1.png)
> 
> 
> evidencias del soap 
> 
> ![img_2.png](img_2.png)
> 
> 
>parte del curl  del soap 
> 
> ![img_3.png](img_3.png)
Comandos usados y resultado obtenido al probar ambos servicios (verificado
con `curl`):

```
== WSDL ==
<?xml version="1.0" encoding="UTF-8"?> ...

== SOAP: sumar 5 + 3 ==
<resultado>8</resultado>

== REST: sumar 5 + 3 ==
{"a":5,"b":3,"resultado":8}

== REST: error sin 'b' ==
codigo: 400
```

---

## 7. Comparación entre SOAP y REST

> ✏️ Personalicen este párrafo con su propia reflexión de equipo antes
> de entregar; esto es solo un punto de partida.

Al implementar la misma operación con ambos estilos, la diferencia más
notoria fue el esfuerzo previo: SOAP exige definir primero un contrato
(WSDL) con su estructura de datos, mensajes y binding antes de escribir
una sola línea de lógica, mientras que en REST bastó con definir un
recurso y devolver JSON directamente. REST resultó más simple y rápido
de implementar y probar, sobre todo porque no depende de un XML pesado
para cada petición. Usaríamos **SOAP** en integraciones empresariales o
financieras donde se necesita un contrato estricto, seguridad avanzada
(WS-Security) y transacciones formales. Usaríamos **REST** para APIs web
o móviles modernas, donde se prioriza la simplicidad, el bajo consumo de
datos (JSON vs XML) y la facilidad de integración con cualquier cliente
HTTP.
