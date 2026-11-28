# 6. Laboratório e exercícios

> Execute o laboratório **somente** no ambiente do curso ou em instalação local própria.

## 6.1 Laboratório guiado — o ciclo completo

Vamos praticar o **ciclo completo** nos dois temas do módulo, como um profissional de segurança faria.

```text
ENCONTRAR → ENTENDER → TESTAR → IMPACTO → CORRIGIR → RETESTAR → REGISTRAR
```

### Parte 1 — XSS

**Etapa 1 — Encontrar.** Liste todos os pontos em que a aplicação **mostra algo que o usuário digitou**: busca, comentários, nome de perfil, mensagens de erro, parâmetros de URL.

**Etapa 2 — Entender.** Para cada ponto: o dado é mostrado **na mesma resposta** (refletido), **gravado e exibido depois** (armazenado) ou **inserido por JavaScript** (DOM)?

**Etapa 3 — Testar.** Em cada ponto, nesta ordem:

1. `<b>teste</b>` — vira negrito? (prova que HTML é interpretado)
2. `<img src=x onerror="alert(document.domain)">` — executa?
3. Veja o **código-fonte** (Ctrl+U): o texto está escapado (`&lt;`) ou cru?

**Etapa 4 — Impacto.** O que seria possível se o script rodasse no navegador de um **administrador**? O cookie de sessão tem `HttpOnly`?

**Etapa 5 — Corrigir.** Troque `th:utext` por `th:text` (ou `innerHTML` por `textContent`), aplique CSP e `HttpOnly`.

**Etapa 6 — Retestar.** Repita os testes da etapa 3: devem aparecer como **texto**. Confirme que a busca por `camiseta` continua funcionando. **Apague** os comentários maliciosos que ficaram no banco do laboratório.

### Parte 2 — Controle de acesso

**Etapa 1 — Encontrar.** Liste endpoints que recebem **identificadores** (`/pedidos/{id}`) e endpoints **administrativos**.

**Etapa 2 — Entender.** Para cada um, escreva **a regra de negócio**: *quem* deveria acessar? Sem essa regra, não há como saber se há falha.

**Etapa 3 — Testar** com **duas contas** (maria e joao) e uma admin:

1. Como Maria, consulte `/pedidos/100` e depois `/pedidos/101`.
2. Como Maria, chame `/admin/usuarios` direto na URL.
3. Como Maria, envie `PUT /perfil` com `"role":"ADMIN"`.
4. Sem login, chame `/pedidos/100`.

**Etapa 4 — Impacto.** Quais dados de terceiros foram expostos? Há dados pessoais (LGPD)?

**Etapa 5 — Corrigir.** Filtre pelo dono, proteja `/admin/**`, use DTO, negue por padrão.

**Etapa 6 — Retestar.** Preencha a **matriz de autorização** (seção 5.6) e confirme que cada célula dá o resultado esperado, **incluindo o uso legítimo**.

## 6.2 Exercícios

### Nível 1 — Conceitos

**1.** Marque **V** ou **F**:

| Afirmação | V/F |
|---|:---:|
| XSS acontece quando o navegador interpreta dado do usuário como código | |
| XSS armazenado exige que a vítima clique em um link malicioso | |
| Bloquear a palavra `<script>` elimina o XSS | |
| `HttpOnly` impede que um script injetado execute | |
| Estar autenticado significa estar autorizado | |
| Esconder um botão no HTML protege a função no servidor | |
| Trocar IDs sequenciais por UUID corrige o IDOR | |

**2.** Complete: "No SQL Injection o intérprete é o ________; no XSS é o ________."

**3.** Diferencie autenticação de autorização com um exemplo do dia a dia.

**4.** Cite três impactos de um XSS armazenado em uma página vista por administradores.

### Nível 2 — Análise de código

**5.** Quais trechos abaixo são vulneráveis a XSS? Justifique.

```html
<!-- A --> <p th:text="${comentario}"></p>
<!-- B --> <p th:utext="${comentario}"></p>
```

```javascript
// C
div.innerHTML = params.get("nome");
// D
div.textContent = params.get("nome");
```

```java
// E
return "<p>Olá, " + HtmlUtils.htmlEscape(nome) + "</p>";
// F
return "<p>Olá, " + nome + "</p>";
```

**6.** Por que o código abaixo, mesmo escapando HTML, continua perigoso?

```html
<a th:href="${site}">Site do vendedor</a>
```

**7.** Identifique a falha de controle de acesso em cada trecho e diga se é horizontal, vertical ou ambos:

```java
// G
@GetMapping("/faturas/{id}")
public Fatura ver(@PathVariable Long id) { return repo.findById(id).orElseThrow(); }

// H
@DeleteMapping("/admin/produtos/{id}")
public void apagar(@PathVariable Long id) { repo.deleteById(id); }

// I
@PutMapping("/conta")
public Usuario salvar(@RequestBody Usuario u) { return repo.save(u); }
```

**8.** O código abaixo é seguro? Explique.

```java
@GetMapping("/pedidos")
public List<Pedido> listar(@RequestParam Long usuarioId) {
    return repo.findByUsuarioId(usuarioId);
}
```

### Nível 3 — Aplicação

**9.** Corrija os trechos G, H e I do exercício 7.

**10.** Uma tela de perfil mostra o "nome de exibição" dentro de `<input value="...">`, montado por concatenação. Que tipo de caractere permite escapar do atributo? Como corrigir?

**11.** Monte o **registro de vulnerabilidade** do IDOR do laboratório (título, local, categoria OWASP, evidência, impacto, severidade, correção).

**12.** Monte uma **matriz de autorização** (anônimo, USER dono, USER outro, ADMIN) para os endpoints `GET /pedidos/{id}`, `DELETE /pedidos/{id}` e `GET /admin/relatorios`.

**13.** Escreva dois testes automatizados: um que verifique que o XSS é escapado e outro que verifique que o usuário comum não acessa `/admin/**`.

### Desafios de reflexão

**14.** Um sistema usa CSP com `script-src 'self' 'unsafe-inline'`. Por que isso enfraquece muito a proteção?

**15.** Por que um XSS em uma área de baixo privilégio pode virar um problema de controle de acesso?

**16.** Um gerente diz: "Nossos IDs são UUID, então ninguém consegue ver pedidos de outros". Qual é a resposta?

## 6.3 Gabarito

### Nível 1

**1.** V, F, F, F, F, F, F.

- XSS armazenado **não** exige clique: atinge quem abrir a página.
- Há muitas formas de executar script (`onerror`, `onload`, `javascript:`).
- `HttpOnly` protege o cookie contra **leitura**, não impede a execução do script.
- Autenticado ≠ autorizado.
- Esconder botão é só UX.
- UUID dificulta adivinhar, mas não substitui a verificação.

**2.** banco de dados; navegador.

**3.** Autenticação: mostrar o crachá na portaria (quem é você). Autorização: a catraca de cada andar decide se aquele crachá abre aquele andar.

**4.** Por exemplo: executar ações com privilégios de admin (excluir usuários), phishing dentro do site legítimo, alteração de dados em massa, roubo de sessão se o cookie não tiver `HttpOnly`.

### Nível 2

**5.**

| Trecho | Vulnerável? | Motivo |
|---|---|---|
| A | Não | `th:text` escapa automaticamente |
| B | **Sim** | `th:utext` insere HTML cru |
| C | **Sim** | `innerHTML` interpreta HTML |
| D | Não | `textContent` trata como texto |
| E | Não | Valor codificado |
| F | **Sim** | Concatenação sem codificação |

**6.** Escapar HTML não impede `javascript:alert(1)` no `href`: ao clicar, executa. É preciso validar o **esquema** (`http`/`https`) antes de usar a URL.

**7.**

| Trecho | Falha | Tipo |
|---|---|---|
| G | IDOR: não verifica se a fatura é do usuário | Horizontal |
| H | Função administrativa sem checagem de perfil | Vertical |
| I | Mass assignment: aceita `role`/`id` do cliente | Vertical (e horizontal, se aceitar `id`) |

**8.** **Não.** O `usuarioId` vem do cliente: qualquer um pode listar os pedidos de outro trocando o parâmetro. O ID deve vir da sessão/token.

### Nível 3

**9.**

```java
// G ✅
@GetMapping("/faturas/{id}")
public Fatura ver(@PathVariable Long id, Authentication auth) {
    return repo.findByIdAndUsuarioId(id, usuarioDoToken(auth).getId())
               .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
}

// H ✅
@PreAuthorize("hasRole('ADMIN')")
@DeleteMapping("/admin/produtos/{id}")
public void apagar(@PathVariable Long id) { repo.deleteById(id); }
// + .requestMatchers("/admin/**").hasRole("ADMIN") na configuração de segurança

// I ✅
public record ContaRequest(String nome, String email) {}

@PutMapping("/conta")
public Usuario salvar(@RequestBody ContaRequest req, Authentication auth) {
    Usuario u = usuarioDoToken(auth);
    u.setNome(req.nome());
    u.setEmail(req.email());
    return repo.save(u);
}
```

**10.** A **aspa dupla** (`"`) fecha o atributo e permite adicionar `onfocus="..."`, `autofocus` etc. Correção: codificar HTML (`th:value`/`th:text`, que escapa as aspas) e manter **sempre aspas** no atributo.

**11.**

```text
Título:       IDOR em consulta de pedidos
Local:        GET /pedidos/{id}
Categoria:    OWASP Top 10 — Broken Access Control
Evidência:    "maria" (id 2) obteve o pedido 101, de "joao" (id 3)
Impacto:      Leitura de dados pessoais e comerciais de qualquer cliente (LGPD)
Severidade:   Alta
Correção:     Filtrar pelo dono (findByIdAndUsuarioId) usando o usuário da sessão; 404 em caso negativo
```

**12.**

| Endpoint | Anônimo | USER (dono) | USER (outro) | ADMIN |
|---|:---:|:---:|:---:|:---:|
| `GET /pedidos/{id}` | 401 | 200 | 404 | conforme regra |
| `DELETE /pedidos/{id}` | 401 | 200 (se permitido) | 404 | conforme regra |
| `GET /admin/relatorios` | 401 | 403 | 403 | 200 |

**13.**

```java
@Test
void comentarioMaliciosoEhEscapado() throws Exception {
    mvc.perform(get("/busca").param("q", "<img src=x onerror=alert(1)>"))
       .andExpect(content().string(containsString("&lt;img")))
       .andExpect(content().string(not(containsString("<img src=x"))));
}

@Test
@WithMockUser(roles = "USER")
void usuarioComumNaoAcessaAdmin() throws Exception {
    mvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
}
```

### Desafios

**14.** `'unsafe-inline'` permite scripts e manipuladores de evento **inline**, que é justamente o que o XSS injeta. A CSP deixa de bloquear o ataque.

**15.** Porque o script roda no navegador de quem abrir a página, inclusive de administradores, e faz requisições com o poder deles (escalonamento vertical). Controles de acesso e XSS se agravam mutuamente.

**16.** UUID dificulta **adivinhar** o ID, mas não verifica **quem** pede. Se um UUID vazar (link, log, outra API), o acesso continua aberto. A correção é verificar a autorização no servidor.

## 6.4 Modelo de relatório do laboratório

```markdown
# Relatório — Laboratório XSS e Controle de Acesso

**Aluno:** ______   **Data:** ______   **Ambiente:** laboratório local

## 1. Mapeamento
Pontos que exibem dados do usuário: ...
Endpoints com identificador / administrativos: ...

## 2. Comportamento normal
...

## 3. Testes de segurança
| # | Teste | Resultado observado |
|---|---|---|

## 4. Vulnerabilidades encontradas
Título / local / categoria OWASP / evidência / impacto / severidade

## 5. Correção aplicada
(código antes e depois)

## 6. Reteste
| Teste | Antes | Depois |
|---|---|---|
Uso legítimo continua funcionando? ____

## 7. Conclusões
O que aprendi / defesas adicionais que recomendo
```

## 6.5 Autoavaliação

Marque o que você já consegue fazer sozinho:

- [ ] Explicar XSS e relacioná-lo ao SQL Injection
- [ ] Diferenciar XSS refletido, armazenado e DOM
- [ ] Reconhecer `th:utext` e `innerHTML` como pontos de risco
- [ ] Corrigir XSS com codificação de saída
- [ ] Explicar o papel de CSP e `HttpOnly`
- [ ] Diferenciar autenticação de autorização
- [ ] Reconhecer e corrigir IDOR
- [ ] Proteger funções administrativas no servidor
- [ ] Evitar mass assignment com DTO
- [ ] Montar uma matriz de autorização e testá-la
