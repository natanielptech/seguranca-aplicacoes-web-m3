# laboratorio-xss-java17

Laboratório do Módulo 3: aplicação Spring Boot com rotas **vulneráveis** (`/vulneravel/**`) e **seguras** (`/seguro/**`) a XSS, e uma interface HTML que reúne todos os pontos da aula.

- Java 17 · Spring Boot 4.2 · Thymeleaf · H2 em memória · OWASP Java HTML Sanitizer
- ⚠️ Contém código propositalmente inseguro. Rode apenas localmente.

```bash
mvn spring-boot:run   # http://localhost:8080  (interface do laboratório)
mvn test              # 17 testes: o mesmo payload executa na vulnerável e vira texto na segura
```

- Interface do laboratório: **http://localhost:8080**
- Console do banco H2: **http://localhost:8080/h2-console** (JDBC URL `jdbc:h2:mem:laboratorio-xss`, user `sa`, senha vazia)

Guia completo: [`../08-laboratorio-java-xss.md`](../08-laboratorio-java-xss.md).
