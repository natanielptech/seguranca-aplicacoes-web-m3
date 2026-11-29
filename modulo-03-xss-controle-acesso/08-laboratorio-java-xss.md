# 8. Laboratório prático em Java + Spring Boot: XSS na prática

> **Aviso:** os projetos [`laboratorio-xss/`](laboratorio-xss) e [`laboratorio-xss-java17/`](laboratorio-xss-java17) contêm rotas **propositalmente vulneráveis**. Rode somente na sua máquina, nunca exponha em rede ou Internet, e nunca use essas técnicas em sistemas de terceiros sem autorização.

## 8.1 O que é o projeto

Uma aplicação Spring Boot com **duas versões de cada ponto da aula**, para comparar lado a lado. A diferença entre as versões está nos **templates Thymeleaf** (`templates/vulneravel` x `templates/seguro`): `th:utext` (HTML cru) contra `th:text` (codificado).

Stack: **Spring Boot 4.2**, **Thymeleaf**, **H2 em memória** e **OWASP Java HTML Sanitizer**. Há duas cópias idênticas do laboratório: [`laboratorio-xss/`](laboratorio-xss) para **Java 25** e [`laboratorio-xss-java17/`](laboratorio-xss-java17) para **Java 17**.

| Ponto da aula | ❌ Vulnerável | ✅ Seguro | Tópico |
|---|---|---|---|
| XSS refletido | `/vulneravel/busca?q=` | `/seguro/busca?q=` | 1.6a, 2.4 |
| XSS armazenado | `/vulneravel/comentarios` | `/seguro/comentarios` | 1.6b, 2.4 |
| XSS baseado em DOM | `/dom/vulneravel.html#nome` | `/dom/seguro.html#nome` | 1.6c |
| Contexto: atributo HTML | `/vulneravel/perfil?nome=` | `/seguro/perfil?nome=` | 1.8, 3.3 |
| Contexto: URL (`href`) | `/vulneravel/link?url=` | `/seguro/link?url=` | 1.8, 3.3 |
| "Correção" que falha (blacklist) | `/vulneravel/busca-filtrada?q=` | `/seguro/busca?q=` | 3.4 |
| HTML do usuário (sanitização) | `/vulneravel/rico?html=` | `/seguro/rico?html=` | 3.5 |
| CSP | `/vulneravel/busca?q=` | `/vulneravel/busca?q=&csp=true` | 3.5 |
| Cookies e `HttpOnly` | `POST /api/cookies/definir` | (dois cookies, um com `HttpOnly`) | 1.7, 3.5 |

Rotas auxiliares: `POST /comentarios` (grava sem alterar o texto), `POST /comentarios/limpar` (remove só os comentários de teste), `GET /api/cookies/servidor`.

## 8.2 Como executar

Pré-requisito: **JDK 25** para a primeira cópia ou **JDK 17** para a alternativa. Não é necessário instalar Maven: ambas as pastas incluem o Maven Wrapper, que baixa o Maven automaticamente na primeira execução.

```bash
cd modulo-03-xss-controle-acesso/laboratorio-xss

./mvnw spring-boot:run   # Linux/macOS
./mvnw test
```

No Windows, use `mvnw.cmd spring-boot:run` e `mvnw.cmd test` no Prompt de Comando; no PowerShell, use `.\mvnw.cmd`. Para Java 17, entre em `modulo-03-xss-controle-acesso/laboratorio-xss-java17` e execute os mesmos comandos.

## 8.3 A interface visual (http://localhost:8080)

O menu lateral tem **um item por ponto da aula**. Em cada um:

1. **Conceito** e **correção** resumidos no topo;
2. campos de entrada e **payloads prontos** (verdes = uso normal, vermelhos = ataque);
3. botão **Executar nos dois**, que abre a versão vulnerável e a segura **lado a lado** em `iframe`;
4. abaixo de cada painel, o **código-fonte HTML devolvido** e o cabeçalho `Content-Security-Policy`.

Dois itens são especiais:

- **Impacto: cookies e HttpOnly:** define dois cookies, mostra o que o `document.cookie` enxerga e o que o servidor recebe, e simula um XSS lendo cookies.
- **Reteste automático:** envia os mesmos payloads às duas versões e procura o trecho perigoso **cru** na resposta. Esperado: a coluna "vulnerável" mostra `EXPLORÁVEL` e a "segura" só mostra verde. Também confirma que o uso legítimo continua funcionando.

> Janelas `alert` são esperadas: são a prova de conceito de que o script executou. Para o ponto de **URL**, clique no link dentro do painel.

## 8.4 Onde está a diferença no código

### Refletido e armazenado

```html
<!-- ❌ vulneravel/busca.html -->
<span th:utext="${q}"></span>

<!-- ✅ seguro/busca.html -->
<span th:text="${q}"></span>
```

No armazenado, os dois painéis leem **o mesmo comentário do mesmo banco** (confira no `/h2-console`). O dado nunca é alterado ao gravar: **a correção está na saída**.

### DOM

```javascript
// ❌ dom/vulneravel.html
el.innerHTML = "Olá, " + nome;
// ✅ dom/seguro.html
el.textContent = "Olá, " + nome;
```

### Atributo HTML

```html
<!-- ❌ aspa dupla no valor fecha o atributo e permite onfocus=... -->
<div th:utext="|<input value=&quot;${nome}&quot;>|"></div>

<!-- ✅ th:value codifica as aspas -->
<input type="text" th:value="${nome}">
```

### URL (`href`)

Escapar HTML **não impede** `javascript:alert(1)`. A versão segura valida o esquema no servidor:

```java
static boolean urlSegura(String url) {
    String scheme = URI.create(url.trim()).getScheme();
    return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
}
```

### Blacklist (o que NÃO funciona)

```java
q.replace("<script>", "").replace("</script>", "")   // ❌
```

Payload `<scr<script>ipt>alert(1)</scr</script>ipt>`: ao remover o `<script>` do meio, o filtro **reconstrói** a tag. E `<img onerror=...>` nem usa a palavra.

### Sanitização (quando HTML é necessário)

```java
PolicyFactory SANITIZER = Sanitizers.FORMATTING.and(Sanitizers.LINKS);
String limpo = SANITIZER.sanitize(htmlDoUsuario);   // mantém <b>, <i>, links http(s); remove script e eventos
```

### CSP

```http
Content-Security-Policy: default-src 'self'; script-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'self'
```

Aplicada a **todas** as rotas `/seguro/**` por um interceptor (`WebConfig`). Na demonstração de CSP, a rota **vulnerável** também a recebe com `&csp=true`: o código continua inseguro, mas o navegador **recusa** o script inline (veja o erro no console). Isso mostra que a CSP é **camada extra**, não substitui a codificação.

### Cookies

```java
ResponseCookie.from("sessao_com_httponly", "...").httpOnly(true).sameSite("Lax").build();
```

`HttpOnly` impede a **leitura** pelo JavaScript; não impede o XSS de executar nem de fazer requisições em nome da vítima.

## 8.5 Reteste

Roda tudo no navegador (item **Reteste automático**) ou via `mvn test`, que cobre:

| Cenário | Vulnerável | Segura |
|---|---|---|
| `<img onerror>` na busca | volta como HTML cru | volta como `&lt;img ...` |
| Comentário armazenado | executa para todos | texto para todos |
| `" autofocus onfocus=...` no atributo | quebra o atributo | `&quot;` |
| `javascript:` no `href` | vai para o `href` | URL recusada |
| `<script>` e `onerror` em HTML rico | passam | removidos (`<b>` permanece) |
| Cabeçalho CSP | ausente | presente |
| Busca legítima (`camiseta`) | funciona | **continua funcionando** |

## 8.6 Atividades sugeridas

1. Em cada ponto do menu, execute o payload de ataque e **anote o que aconteceu em cada painel**.
2. No XSS armazenado, grave o comentário malicioso, abra o `/h2-console` e rode `SELECT * FROM comments;`. O dado foi alterado? (Não: a correção é na saída.)
3. No item **CSP**, abra o console do navegador (F12) e leia a mensagem de bloqueio. Depois remova `th:utext` por `th:text` no template e explique por que as **duas** defesas importam.
4. No item **blacklist**, crie um payload que burle o filtro **sem** usar `<img>`. (Dica: letras maiúsculas e minúsculas, ou `<svg onload=...>`.)
5. **Desafio:** adicione ao laboratório um endpoint `/seguro/mensagem` que exibe uma mensagem dentro de um `<script>` (contexto JavaScript). Qual é a forma segura de entregar esse dado? (Dica: atributo `data-*` ou JSON.)
6. **Reflexão:** por que `HttpOnly` não resolve o XSS?
