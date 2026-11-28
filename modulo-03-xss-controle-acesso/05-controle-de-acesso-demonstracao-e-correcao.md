# 5. Demonstração prática e correção — Controle de Acesso

> **Ambiente:** somente o laboratório do curso (ou instalação local própria). Nunca teste em sistemas de terceiros.

## 5.1 Cenário

Uma loja de laboratório com **pedidos** e uma **área administrativa**.

Usuários do laboratório (senhas em texto puro **apenas porque é laboratório**; o certo é hash, módulo 5):

| id | name | password | role |
|---:|---|---|---|
| 1 | admin | Adm!n#2024 | ADMIN |
| 2 | maria | abc123 | USER |
| 3 | joao | senha456 | USER |

Pedidos:

| id | dono (user_id) | descrição | valor |
|---:|---:|---|---:|
| 100 | 2 (maria) | Camiseta | 59,90 |
| 101 | 3 (joao) | Notebook | 4.500,00 |
| 102 | 3 (joao) | Mouse | 80,00 |

Endpoints:

| Método | Rota | Quem deveria acessar |
|---|---|---|
| `GET` | `/pedidos/{id}` | **Só o dono** do pedido |
| `GET` | `/pedidos` | Cada usuário vê **os seus** |
| `GET` | `/admin/usuarios` | Somente **ADMIN** |
| `DELETE` | `/admin/usuarios/{id}` | Somente **ADMIN** |
| `PUT` | `/perfil` | O próprio usuário, **sem alterar o `role`** |

## 5.2 Parte A — Comportamento normal

Maria faz login e usa a aplicação.

| Teste | Requisição (como Maria) | Resultado esperado |
|---|---|---|
| 1 | `GET /pedidos/100` | 200, pedido da Maria |
| 2 | `GET /pedidos` | 200, só o pedido 100 |
| 3 | `GET /admin/usuarios` | **403 Forbidden** |

> A coluna "esperado" é a **regra de negócio**. Um teste de controle de acesso compara o que a aplicação **faz** com o que ela **deveria** fazer.

## 5.3 Parte B — Demonstrando as falhas

### Teste 1 — IDOR: trocar o número do pedido

Maria está logada e consulta o pedido dela:

```http
GET /pedidos/100 HTTP/1.1
Cookie: JSESSIONID=sessao-da-maria
```

Ela altera **só o número** na URL:

```http
GET /pedidos/101 HTTP/1.1
Cookie: JSESSIONID=sessao-da-maria
```

**Resultado na versão vulnerável:** 200, com o **Notebook do João**. A aplicação confirma **quem** é a Maria (autenticação) mas não pergunta **se o pedido é dela** (autorização).

Para varrer: repetir com 102, 103... Em segundos o atacante lê **todos** os pedidos. Em uma loja real, isso vazaria nomes, endereços e telefones de clientes.

### Teste 2 — Acesso forçado a função administrativa

O menu de Maria **não mostra** "Admin". Mas:

```http
GET /admin/usuarios HTTP/1.1
Cookie: JSESSIONID=sessao-da-maria
```

**Resultado na versão vulnerável:** 200, com a **lista de todos os usuários** (e senhas). A proteção era só **ocultar o link** no HTML.

### Teste 3 — Escalonamento vertical por ação destrutiva

```http
DELETE /admin/usuarios/3 HTTP/1.1
Cookie: JSESSIONID=sessao-da-maria
```

**Resultado na versão vulnerável:** 200 e o João foi removido por uma usuária comum.

### Teste 4 — Mass assignment: promover a si mesma a admin

O formulário de perfil envia nome e e-mail:

```http
PUT /perfil HTTP/1.1
Content-Type: application/json

{"nome": "Maria", "email": "maria@x.com"}
```

O atacante adiciona um campo que a tela nunca mostraria:

```http
PUT /perfil HTTP/1.1
Content-Type: application/json

{"nome": "Maria", "email": "maria@x.com", "role": "ADMIN"}
```

**Resultado na versão vulnerável:** 200, e Maria agora **é ADMIN**. A aplicação copiou para a entidade **tudo** o que veio no JSON.

### Teste 5 — Campo oculto e cookie editável

Se o front-end envia `<input type="hidden" name="perfil" value="USER">` ou grava `perfil=USER` em cookie, nas DevTools basta **editar o valor** para `ADMIN`.

### Resumo visual: normal x ataque

```text
NORMAL
  Maria:  GET /pedidos/100        → 200 (é dela)
  Maria:  GET /admin/usuarios     → 403

ATAQUE (versão vulnerável)
  Maria:  GET /pedidos/101        → 200  (é do João!)
  Maria:  GET /admin/usuarios     → 200  (não é admin!)
  Maria:  PUT /perfil role=ADMIN  → 200  (virou admin!)
```

### Registrando a evidência

```text
Título:       IDOR em consulta de pedidos
Local:        GET /pedidos/{id}
Categoria:    OWASP Top 10 — Broken Access Control
Evidência:    usuária "maria" (id 2) obteve o pedido 101, pertencente a "joao" (id 3)
Impacto:      Leitura de dados pessoais e comerciais de qualquer cliente (LGPD)
Severidade:   Alta
Correção:     Verificar o dono do pedido no servidor, a cada requisição
```

## 5.4 Onde está a vulnerabilidade? (código)

### IDOR

```java
@GetMapping("/pedidos/{id}")
public Pedido buscar(@PathVariable Long id) {
    return pedidoRepository.findById(id).orElseThrow();   // ❌ não olha quem está pedindo
}
```

Falta a pergunta: **"este pedido pertence ao usuário autenticado?"**

### Função administrativa sem proteção

```java
@GetMapping("/admin/usuarios")
public List<Usuario> listar() {                            // ❌ nenhuma checagem de perfil
    return usuarioRepository.findAll();
}
```

### Mass assignment

```java
@PutMapping("/perfil")
public Usuario atualizar(@RequestBody Usuario dados) {     // ❌ a entidade inteira (inclusive role)
    dados.setId(usuarioLogado().getId());
    return usuarioRepository.save(dados);
}
```

## 5.5 A correção

### Correção 1 — Verificar o dono do recurso (contra IDOR)

**Opção A: a própria consulta já filtra pelo usuário** (preferível, não existe "esquecer de checar"):

```java
@GetMapping("/pedidos/{id}")
public Pedido buscar(@PathVariable Long id, Authentication auth) {
    Long usuarioId = usuarioDoToken(auth).getId();
    return pedidoRepository.findByIdAndUsuarioId(id, usuarioId)   // ✅ filtra pelo dono
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
}
```

```java
public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    Optional<Pedido> findByIdAndUsuarioId(Long id, Long usuarioId);
    List<Pedido> findByUsuarioId(Long usuarioId);
}
```

**Opção B: checagem declarativa com Spring Security**

```java
@PostAuthorize("returnObject.usuarioId == authentication.principal.id")
@GetMapping("/pedidos/{id}")
public Pedido buscar(@PathVariable Long id) { ... }
```

> Note: o `usuarioId` vem do **usuário autenticado** (sessão/token), **nunca** de um parâmetro enviado pelo cliente.

**Por que responder `404` e não `403`?** Com `403` o atacante descobre que o pedido 101 *existe*. Com `404`, "não existe" e "não é seu" são indistinguíveis.

### Correção 2 — Proteger funções por perfil (negar por padrão)

Regra **centralizada** na configuração de segurança:

```java
@Bean
SecurityFilterChain filtros(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a
            .requestMatchers("/admin/**").hasRole("ADMIN")      // ✅ só admin
            .requestMatchers("/login", "/css/**").permitAll()
            .anyRequest().authenticated()                       // ✅ negar por padrão
    );
    return http.build();
}
```

Com **defesa em profundidade**, também no método:

```java
@PreAuthorize("hasRole('ADMIN')")
@DeleteMapping("/admin/usuarios/{id}")
public void excluir(@PathVariable Long id) { ... }
```

(Para `@PreAuthorize`/`@PostAuthorize` funcionarem, habilite `@EnableMethodSecurity`.)

### Correção 3 — Mass assignment: não aceitar o que o cliente não pode definir

Use um **DTO** só com os campos permitidos:

```java
public record AtualizarPerfilRequest(String nome, String email) {}   // ✅ sem "role"

@PutMapping("/perfil")
public Usuario atualizar(@RequestBody AtualizarPerfilRequest req, Authentication auth) {
    Usuario u = usuarioDoToken(auth);
    u.setNome(req.nome());
    u.setEmail(req.email());          // role nunca é tocado
    return usuarioRepository.save(u);
}
```

Regra: **o `role` só é alterado por código/fluxo administrativo**, nunca por dado vindo do corpo da requisição comum.

### Correção 4 — Nunca confiar em dados de perfil vindos do cliente

Perfil e identidade **vêm da sessão/token validado no servidor**. Cookies e campos ocultos com `perfil=USER` não valem nada. Se usar JWT, ele precisa ser **assinado** e validado a cada requisição.

### Correção 5 — Todos os métodos HTTP

A regra deve cobrir `GET`, `POST`, `PUT`, `DELETE` e `PATCH`. Com `requestMatchers("/admin/**")` sem restringir método, todos ficam protegidos.

### Correção 6 — Registrar tentativas negadas

```java
log.warn("Acesso negado: usuario={} recurso={}", usuarioId, request.getRequestURI());
```

Muitos `403`/`404` seguidos de um mesmo usuário indicam **varredura** (alguém testando IDs).

## 5.6 Reteste: provando que a correção funcionou

| Teste | Requisição (como Maria) | Antes | Depois |
|---|---|---|---|
| 1 | `GET /pedidos/100` (dela) | 200 | **200** (uso legítimo continua) |
| 2 | `GET /pedidos/101` (do João) | 200 ❌ | **404** |
| 3 | `GET /admin/usuarios` | 200 ❌ | **403** |
| 4 | `DELETE /admin/usuarios/3` | 200 ❌ | **403** |
| 5 | `PUT /perfil` com `"role":"ADMIN"` | virou admin ❌ | `role` ignorado (continua USER) |
| 6 | `GET /admin/usuarios` (como **admin**) | 200 | **200** (admin continua funcionando) |
| 7 | sem login: `GET /pedidos/100` | 200 ❌ | **401** |

### Boa prática: teste automatizado com perfis diferentes

```java
@Test
@WithMockUser(username = "maria")
void mariaNaoLePedidoDoJoao() throws Exception {
    mvc.perform(get("/pedidos/101")).andExpect(status().isNotFound());
}

@Test
@WithMockUser(username = "maria", roles = "USER")
void usuarioComumNaoAcessaAdmin() throws Exception {
    mvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
}

@Test
@WithMockUser(username = "admin", roles = "ADMIN")
void adminAcessaAdmin() throws Exception {
    mvc.perform(get("/admin/usuarios")).andExpect(status().isOk());
}
```

> Em controle de acesso, o teste mais valioso é o **teste negativo**: "o usuário A **não consegue** acessar o recurso do usuário B". Monte uma **matriz de perfis x endpoints** e teste cada célula.

### Matriz de autorização (modelo)

| Endpoint | Anônimo | USER (dono) | USER (outro) | ADMIN |
|---|:---:|:---:|:---:|:---:|
| `GET /pedidos/{id}` | 401 | 200 | **404** | conforme regra |
| `GET /admin/usuarios` | 401 | **403** | **403** | 200 |
| `DELETE /admin/usuarios/{id}` | 401 | **403** | **403** | 200 |
| `PUT /perfil` | 401 | 200 (sem `role`) | n/a | 200 |

## 5.7 O ciclo completo

```text
ENCONTRAR  → endpoints que recebem id ou que são "administrativos"
ENTENDER   → o servidor confia no cliente em vez de verificar a permissão
TESTAR     → trocar IDs, chamar URLs "escondidas", enviar campos extras
IMPACTO    → leitura/alteração de dados de outros, controle total
CORRIGIR   → verificar dono, perfil por rota, DTO, negar por padrão
RETESTAR   → matriz de perfis x endpoints; uso legítimo continua
```

## Fixando

1. Por que o IDOR é uma falha de **autorização** e não de **autenticação**?
2. Por que a regra de `/admin/**` deve ficar no servidor e não apenas esconder o menu?
3. Por que o `usuarioId` deve vir da sessão e não de um parâmetro?
4. Como um DTO ajuda a evitar mass assignment?
5. Por que responder `404` em vez de `403` pode ser melhor para recursos de outros usuários?

<details>
<summary>Respostas</summary>

1. Porque o usuário **está** autenticado (a aplicação sabe quem ele é); o que falta é verificar se ele **pode** acessar aquele objeto.
2. Porque o atacante chama a URL diretamente; esconder o link é só aparência.
3. Porque o cliente pode enviar o ID de outra pessoa. O dado confiável é o da sessão/token validado no servidor.
4. O DTO só tem os campos que o cliente pode definir; campos como `role` não existem nele e são ignorados.
5. Com `404`, o atacante não descobre se o recurso existe; com `403`, ele confirma que existe.
</details>
