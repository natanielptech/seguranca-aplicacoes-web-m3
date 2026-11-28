# 3. Análise do código, correção e reteste — XSS

## 3.1 Onde está a vulnerabilidade?

A falha **não está** na busca nem no formulário de comentários. Está no código que **monta o HTML** com o dado do usuário.

### Código vulnerável (Spring Boot, sem template)

```java
@GetMapping("/busca")
@ResponseBody
public String busca(@RequestParam String q) {
    return "<h2>Resultados para: " + q + "</h2>";   // ❌ dado dentro do HTML, sem tratamento
}
```

### Código vulnerável (Thymeleaf)

```html
<!-- ❌ th:utext = "unescaped text": insere o valor como HTML cru -->
<h2>Resultados para: <span th:utext="${q}"></span></h2>

<!-- ❌ comentários exibidos como HTML cru -->
<li th:each="c : ${comentarios}" th:utext="${c.texto}"></li>
```

### Código vulnerável (JavaScript no navegador, XSS DOM)

```javascript
// ❌ innerHTML interpreta o texto como HTML
resultado.innerHTML = "Você buscou: " + termo;
```

### Lendo linha a linha

| Trecho | O que acontece |
|---|---|
| `"<h2>..." + q + "</h2>"` | O valor `q` vira parte do HTML |
| `th:utext` | Desliga a proteção automática do Thymeleaf |
| `innerHTML` | O navegador interpreta o texto como marcação |

### Como identificar o padrão em qualquer código

Procure **dado do usuário chegando a um "ponto de saída" que interpreta HTML**:

| Linguagem/framework | Padrões perigosos | Alternativa segura |
|---|---|---|
| Java (concatenação) | `"<p>" + dado + "</p>"` | Template com escape automático |
| Thymeleaf | `th:utext`, `[(${...})]` | `th:text`, `[[${...}]]` |
| JSP | `<%= dado %>` | `<c:out value="${dado}"/>` |
| JavaScript | `innerHTML`, `outerHTML`, `document.write` | `textContent`, `createTextNode` |
| React | `dangerouslySetInnerHTML` | `{dado}` (escape automático) |
| Angular | `[innerHTML]`, `bypassSecurityTrust*` | `{{ dado }}` (escape automático) |
| jQuery | `.html(dado)` | `.text(dado)` |

> **Regra prática:** se o nome do método diz "unsafe", "dangerously", "raw", "utext" ou "html", pergunte: *de onde vem esse dado?*

## 3.2 A correção principal: codificação de saída (*output encoding*)

**Codificar** significa transformar caracteres especiais em uma forma que o navegador **mostra como texto**, sem interpretar:

| Caractere | Codificado (HTML) |
|---|---|
| `<` | `&lt;` |
| `>` | `&gt;` |
| `&` | `&amp;` |
| `"` | `&quot;` |
| `'` | `&#x27;` |

Exemplo:

```text
Entrada:     <img src=x onerror="alert(1)">
Codificado:  &lt;img src=x onerror=&quot;alert(1)&quot;&gt;
Navegador:   exibe literalmente  <img src=x onerror="alert(1)">   (como TEXTO)
```

O dado **continua sendo exibido** para o usuário, mas **deixa de ser executado**.

### Código corrigido (Thymeleaf)

```html
<!-- ✅ th:text escapa automaticamente -->
<h2>Resultados para: <span th:text="${q}"></span></h2>

<li th:each="c : ${comentarios}" th:text="${c.texto}"></li>
```

### Código corrigido (sem template, usando a biblioteca do Spring)

```java
import org.springframework.web.util.HtmlUtils;

@GetMapping("/busca")
@ResponseBody
public String busca(@RequestParam String q) {
    return "<h2>Resultados para: " + HtmlUtils.htmlEscape(q) + "</h2>";   // ✅
}
```

### Código corrigido (JavaScript)

```javascript
// ✅ textContent trata o valor sempre como texto
resultado.textContent = "Você buscou: " + termo;
```

### Por que isso resolve?

Porque a codificação **restaura a separação entre dado e código** que o XSS destruiu. É o equivalente, no HTML, à consulta parametrizada do SQL Injection:

```text
SQL:   parâmetro (?)           → o banco trata como DADO
HTML:  codificação de saída    → o navegador trata como TEXTO
```

## 3.3 A codificação depende do contexto

Codificar para HTML **não protege** em todos os lugares. Use a codificação correspondente ao contexto:

| Contexto | Exemplo | O que usar |
|---|---|---|
| Corpo do HTML | `<p>DADO</p>` | Codificação HTML (`th:text`, `HtmlUtils.htmlEscape`) |
| Atributo HTML | `<input value="DADO">` | Codificação HTML **e sempre com aspas** no atributo |
| JavaScript | `var x = 'DADO';` | **Evite**. Passe o dado por JSON ou atributo `data-*` |
| URL (`href`/`src`) | `<a href="DADO">` | Valide o **esquema** (`https:`/`http:`), proíba `javascript:` |
| CSS | `style="color: DADO"` | Evite; use allowlist de valores |

### Atributo `href` — uma armadilha clássica

```html
<!-- ❌ mesmo com escape de HTML, "javascript:alert(1)" continua executando ao clicar -->
<a th:href="${urlDoPerfil}">Meu site</a>
```

Correção: **validar o esquema** antes de usar.

```java
static boolean urlSegura(String url) {
    try {
        String scheme = java.net.URI.create(url).getScheme();
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    } catch (IllegalArgumentException e) {
        return false;
    }
}
```

## 3.4 Atenção: o que NÃO é uma correção confiável

| Tentativa | Por que falha |
|---|---|
| Bloquear a palavra `<script>` | `<img onerror=...>`, `<svg onload=...>` e outros executam código |
| Remover `<` e `>` com `replace` | Não protege contextos de atributo e JavaScript; fácil de contornar |
| Lista de palavras proibidas (*blacklist*) | O atacante só precisa de **uma** forma que você esqueceu |
| Validar só no JavaScript do formulário | O atacante envia a requisição direto ao servidor |
| Codificar na **entrada** (ao gravar) | O dado pode ser usado em outros contextos; codifique **na saída**, para o contexto de uso |

> **Princípio:** *valide a entrada, codifique a saída.* A validação reduz a superfície; a codificação de saída é a defesa que realmente impede a execução.

## 3.5 Defesa em camadas

Mesmo corrigindo o código, adicione camadas para o caso de **uma falha futura** passar despercebida.

### Camada 1 — Content Security Policy (CSP)

A CSP é um cabeçalho HTTP que diz ao navegador **quais fontes de script são permitidas**. Mesmo que um script seja injetado, o navegador o **recusa**.

```http
Content-Security-Policy: default-src 'self'; script-src 'self'; object-src 'none'; base-uri 'none'
```

Efeito: **scripts inline** (`onerror="..."`, `<script>...</script>` no corpo) e de domínios desconhecidos **são bloqueados**.

Em Spring Security:

```java
http.headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives(
    "default-src 'self'; script-src 'self'; object-src 'none'; base-uri 'none'")));
```

> A CSP **complementa**, não substitui, a codificação de saída. Uma política com `'unsafe-inline'` perde quase todo o valor.

### Camada 2 — Cookies `HttpOnly`, `Secure` e `SameSite`

```properties
server.servlet.session.cookie.http-only=true
server.servlet.session.cookie.secure=true
server.servlet.session.cookie.same-site=lax
```

| Atributo | Efeito |
|---|---|
| `HttpOnly` | JavaScript **não consegue ler** o cookie (`document.cookie` não o mostra). Um XSS deixa de roubar a sessão diretamente |
| `Secure` | O cookie só trafega por HTTPS |
| `SameSite` | Limita o envio do cookie em requisições vindas de outros sites |

> `HttpOnly` **não impede** o XSS: o script ainda pode fazer requisições *em nome* da vítima. Ele apenas impede o **roubo do cookie**.

### Camada 3 — Sanitização, quando HTML é realmente necessário

Se o produto **precisa** aceitar HTML do usuário (editor de texto rico), não use `th:utext` direto. Use uma biblioteca de **sanitização** baseada em *allowlist*, como o **OWASP Java HTML Sanitizer**:

```java
PolicyFactory politica = Sanitizers.FORMATTING.and(Sanitizers.LINKS);
String limpo = politica.sanitize(htmlDoUsuario);   // remove scripts e atributos de evento
```

### Camada 4 — Outras boas práticas

- Preferir **frameworks com escape automático** e evitar os "escapes de emergência" (`utext`, `innerHTML`, `dangerouslySetInnerHTML`).
- Validar a entrada (tamanho, formato esperado) como redução de superfície.
- Revisar código e usar análise estática (SAST) que aponte `innerHTML` e `utext`.
- Manter bibliotecas atualizadas.

## 3.6 Reteste: provando que a correção funcionou

Corrigir não basta; é preciso **provar**. Repita **os mesmos testes** do tópico 2:

| Teste | Entrada | Esperado **antes** | Esperado **depois** |
|---|---|---|---|
| 1 | `<b>teste</b>` | Negrito | Texto literal `<b>teste</b>` |
| 2 | `<script>alert('XSS')</script>` | Alert | Texto literal, sem alert |
| 3 | `<img src=x onerror=alert(1)>` | Alert | Texto literal, sem alert |
| 4 | Link malicioso na URL | Alert | Texto literal |
| 5 | Comentário armazenado malicioso | Alert para todos | Texto literal para todos |
| 6 | Busca `camiseta` | Funciona | **Continua funcionando** |

Confirme também no **código-fonte** (Ctrl+U): o texto deve aparecer **escapado** (`&lt;img ...&gt;`).

### O que observar

- O resultado deve ser **texto visível**, nunca um elemento criado.
- O uso legítimo **continua funcionando** (um reteste verifica as duas coisas).
- Nos cabeçalhos da resposta (aba *Network*), confirme `Content-Security-Policy` e a flag `HttpOnly` no cookie.

### Boa prática: teste automatizado

```java
@Test
void buscaDeveEscaparHtml() throws Exception {
    mvc.perform(get("/busca").param("q", "<img src=x onerror=alert(1)>"))
       .andExpect(status().isOk())
       .andExpect(content().string(containsString("&lt;img")))
       .andExpect(content().string(not(containsString("<img src=x"))));
}

@Test
void buscaLegitimaContinuaFuncionando() throws Exception {
    mvc.perform(get("/busca").param("q", "camiseta"))
       .andExpect(content().string(containsString("camiseta")));
}
```

## 3.7 O ciclo completo

```text
ENCONTRAR  → campo que reflete ou guarda entrada
ENTENDER   → o dado entra no HTML sem tratamento
TESTAR     → <b>, <img onerror>, alert(document.domain)
IMPACTO    → sessão, phishing, ações em nome da vítima
CORRIGIR   → codificação de saída por contexto
CAMADAS    → CSP, HttpOnly/Secure/SameSite, sanitização
RETESTAR   → mesmos ataques falham; uso legítimo funciona
```

## Fixando

1. Qual é o equivalente, no XSS, da "consulta parametrizada" do SQL Injection?
2. Por que `th:utext` é perigoso e `th:text` não é?
3. Por que bloquear a palavra `script` não resolve?
4. O que o `HttpOnly` protege, e o que ele **não** protege?
5. Por que a CSP não substitui a codificação de saída?

<details>
<summary>Respostas</summary>

1. A **codificação de saída**: o navegador passa a tratar o dado como texto, não como código.
2. `th:utext` insere o valor como HTML cru; `th:text` o codifica automaticamente.
3. Há muitas outras formas de executar JavaScript (`onerror`, `onload`, `javascript:`...). Listas de bloqueio sempre esquecem alguma.
4. Protege o cookie de ser **lido** por JavaScript. Não impede o script de executar nem de fazer requisições em nome da vítima.
5. É uma camada extra que pode falhar ou estar mal configurada; a causa (dado interpretado como código) só é eliminada pela codificação.
</details>
