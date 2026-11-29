# laboratorio-xss-java17

Laboratório do Módulo 3: aplicação Spring Boot com rotas **vulneráveis** (`/vulneravel/**`) e **seguras** (`/seguro/**`) a XSS, e uma interface HTML que reúne todos os pontos da aula.

- Java 17 · Spring Boot 4.2 · Thymeleaf · H2 em memória · OWASP Java HTML Sanitizer
- ⚠️ Contém código propositalmente inseguro. Rode apenas localmente.

```bash
./mvnw spring-boot:run   # http://localhost:8080 (Linux/macOS)
./mvnw test
```

No Windows, use `mvnw.cmd spring-boot:run` ou `mvnw.cmd test` no Prompt de Comando; no PowerShell, prefixe com `.\`. O Maven Wrapper baixa o Maven automaticamente na primeira execução. É necessário ter o JDK 17 instalado.

- Interface do laboratório: **http://localhost:8080**
- Console do banco H2: **http://localhost:8080/h2-console** (JDBC URL `jdbc:h2:mem:laboratorio-xss`, user `sa`, senha vazia)

Guia completo: [`../08-laboratorio-java-xss.md`](../08-laboratorio-java-xss.md).
