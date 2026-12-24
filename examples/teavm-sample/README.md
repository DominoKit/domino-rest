# Domino REST TeaVM sample

This small browser application calls a generated REST client, reads JSON into a `@JSONMapper` bean, and displays the result. It can be compiled to JavaScript or WebAssembly GC.

## Prerequisites

- JDK 17 or newer
- Maven
- The current `domino-jackson` checkout with its TeaVM adapter installed locally

From the `domino-jackson` repository, install its current development artifacts:

```bash
mvn -B -ntp -pl domino-jackson-teavm -am install
```

From the `domino-rest` repository, install the REST TeaVM adapter and required modules:

```bash
mvn -B -ntp -Ddomino.jackson.version=HEAD-SNAPSHOT -pl domino-rest-teavm -am install
```

## Build and run JavaScript

From this directory:

```bash
mvn -B -ntp verify
python3 -m http.server 8000 --directory target/JAVASCRIPT
```

Open <http://localhost:8000>. The page sends a request to JSONPlaceholder, so the browser needs network access and the service must allow the page's cross-origin request.

## Build and run Wasm GC

Build and serve the Wasm GC output:

```bash
mvn -B -ntp -Dteavm.targetType=WEBASSEMBLY_GC verify
python3 -m http.server 8000 --directory target/WEBASSEMBLY_GC
```

Open <http://localhost:8000/?target=wasm>. Use a current browser with WebAssembly GC support. The generated JavaScript runtime loader and `.wasm` file must be served from the same directory as `index.html`.

The sample demonstrates generated REST calls and JSON mapping. The TeaVM adapter's request transport, response handling, URL-encoded forms, abort behavior, timeout handling, bootstrap, and regex integration are covered by browser tests in `domino-rest-teavm`.
