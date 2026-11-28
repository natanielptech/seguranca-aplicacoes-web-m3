# 7. Resumo, checklist e glossário

## 7.1 O módulo em uma página

```text
XSS
  O quê:      dado do usuário interpretado como CÓDIGO pelo NAVEGADOR
  Tipos:      refletido, armazenado, DOM
  Causa:      dado inserido no HTML sem codificação (th:utext, innerHTML, concatenação)
  Correção:   CODIFICAÇÃO DE SAÍDA por contexto (th:text, textContent)
  Camadas:    CSP, cookies HttpOnly/Secure/SameSite, sanitização com allowlist

CONTROLE DE ACESSO
  O quê:      o usuário FAZ algo que não tem permissão de fazer
  Tipos:      IDOR, horizontal, vertical, acesso forçado, mass assignment
  Causa:      o servidor confia no cliente em vez de verificar a permissão
  Correção:   verificar dono e perfil NO SERVIDOR, a CADA requisição, negar por padrão
  Camadas:    regra centralizada, DTO, 404 para recurso alheio, logs, testes por perfil
```

## 7.2 Comparação com o módulo 2

| | SQL Injection | XSS | Controle de acesso |
|---|---|---|---|
| Quem interpreta | Banco de dados | Navegador | (não é injeção) |
| Erro | Dado vira comando | Dado vira código | Permissão não verificada |
| Correção principal | Consulta parametrizada | Codificação de saída | Autorização no servidor |
| Atenção | Concatenação | `utext`, `innerHTML` | Confiar em UI/ID do cliente |
| Reteste | Mesmo ataque falha | Mesmo ataque vira texto | Matriz perfil x endpoint |

## 7.3 Checklist do desenvolvedor

### XSS

- [ ] Usei **templates com escape automático** (`th:text`, `{{ }}`, `{dado}`)?
- [ ] Não há `th:utext`, `innerHTML`, `document.write`, `dangerouslySetInnerHTML` com dado do usuário?
- [ ] Em `href`/`src`, validei o **esquema** (`http`/`https`)?
- [ ] Atributos HTML sempre entre **aspas**?
- [ ] Quando preciso de HTML do usuário, uso **sanitização** com allowlist?
- [ ] A resposta tem **CSP** sem `'unsafe-inline'`?
- [ ] Cookie de sessão com **`HttpOnly`**, **`Secure`** e **`SameSite`**?
- [ ] Existem **testes** que enviam payloads de XSS?

### Controle de acesso

- [ ] **Negar por padrão**: `anyRequest().authenticated()` e regras explícitas?
- [ ] `/admin/**` e funções privilegiadas protegidas **no servidor**?
- [ ] Cada consulta por ID **filtra pelo dono** (usuário da sessão)?
- [ ] O `usuarioId`/`role` vêm da **sessão/token**, nunca do cliente?
- [ ] Uso **DTOs** para impedir mass assignment?
- [ ] Todos os **métodos HTTP** estão cobertos?
- [ ] Resposta **404** para recursos de outros usuários?
- [ ] Tentativas negadas são **registradas**?
- [ ] Existe **matriz de autorização** e **testes negativos** por perfil?

## 7.4 Glossário

| Termo | Significado |
|---|---|
| **XSS** | *Cross-Site Scripting*: execução de script injetado no navegador da vítima |
| **XSS refletido** | O dado malicioso vem na requisição e é devolvido na resposta |
| **XSS armazenado** | O dado malicioso é gravado e exibido depois a outros usuários |
| **XSS DOM** | A falha está no JavaScript do navegador que insere o dado na página |
| **Codificação de saída** | Transformar caracteres especiais para serem exibidos como texto |
| **Escape automático** | Recurso de frameworks que codifica a saída por padrão |
| **Sanitização** | Remoção de partes perigosas de HTML, baseada em allowlist |
| **CSP** | *Content Security Policy*: cabeçalho que restringe de onde scripts podem vir |
| **HttpOnly** | Atributo de cookie que impede leitura por JavaScript |
| **Secure** | Atributo de cookie que restringe o envio a HTTPS |
| **SameSite** | Atributo de cookie que limita o envio em requisições de outros sites |
| **DOM** | Representação da página que o navegador mantém em memória |
| **Autenticação** | Verificar **quem** é o usuário |
| **Autorização** | Verificar **o que** o usuário pode fazer |
| **Controle de acesso** | Regras que definem quem acessa qual recurso e ação |
| **Broken Access Control** | Categoria OWASP: regras de acesso ausentes ou aplicadas só no cliente |
| **IDOR / BOLA** | Acesso a objeto por identificador, sem checar se pertence ao usuário |
| **BFLA** | Falta de autorização em nível de função (endpoint administrativo) |
| **Escalonamento horizontal** | Acessar recursos de outro usuário do mesmo nível |
| **Escalonamento vertical** | Acessar funções de um nível superior |
| **Forced browsing** | Acessar URLs "escondidas" digitando-as diretamente |
| **Mass assignment** | Aceitar do cliente campos que ele não deveria definir |
| **DTO** | *Data Transfer Object*: objeto só com os campos permitidos na entrada |
| **Deny by default** | Negar por padrão: sem regra explícita, o acesso é bloqueado |
| **Privilégio mínimo** | Dar a cada usuário apenas o acesso necessário |
| **RBAC** | *Role-Based Access Control*: acesso baseado em perfis (papéis) |
| **LGPD** | Lei Geral de Proteção de Dados |
| **Payload** | O conteúdo enviado para testar/explorar uma falha |
| **Prova de conceito (PoC)** | Demonstração mínima e inofensiva de que a falha existe |

## 7.5 Perguntas frequentes

**"Se o framework escapa tudo, ainda preciso me preocupar com XSS?"**
Sim. O escape é automático **por padrão**; basta um `th:utext`, `innerHTML` ou `dangerouslySetInnerHTML` para abrir a brecha. Atenção também a `href`, JavaScript embutido e HTML rico.

**"CSP resolve XSS?"**
Reduz muito o impacto, mas é uma camada extra. A causa se corrige com codificação de saída.

**"Posso confiar no JWT para saber o perfil do usuário?"**
Só se ele for **assinado e validado no servidor** a cada requisição. Um token sem assinatura (ou não validado) é editável pelo cliente.

**"Basta esconder o menu Admin?"**
Não. O atacante chama a URL direto. A verificação precisa estar no servidor.

**"UUID no lugar de ID sequencial resolve o IDOR?"**
Não. Dificulta adivinhar, mas não substitui verificar o dono do recurso.

**"Scanner automático encontra falhas de controle de acesso?"**
Em geral, mal. Ele não conhece as regras de negócio. É preciso **testar com contas de perfis diferentes**.

## 7.6 Referências para aprofundar

- OWASP Top 10: <https://owasp.org/Top10/>
- OWASP XSS Prevention Cheat Sheet: <https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html>
- OWASP Content Security Policy Cheat Sheet: <https://cheatsheetseries.owasp.org/cheatsheets/Content_Security_Policy_Cheat_Sheet.html>
- OWASP Authorization Cheat Sheet: <https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html>
- OWASP Insecure Direct Object Reference Prevention Cheat Sheet: <https://cheatsheetseries.owasp.org/cheatsheets/Insecure_Direct_Object_Reference_Prevention_Cheat_Sheet.html>
- OWASP Mass Assignment Cheat Sheet: <https://cheatsheetseries.owasp.org/cheatsheets/Mass_Assignment_Cheat_Sheet.html>
- OWASP Web Security Testing Guide (WSTG): <https://owasp.org/www-project-web-security-testing-guide/>
- PortSwigger Web Security Academy (laboratórios gratuitos): <https://portswigger.net/web-security/cross-site-scripting> e <https://portswigger.net/web-security/access-control>

## 7.7 Próximo módulo

**Módulo 4 — Ferramentas de análise de segurança (OWASP ZAP).**

Neste módulo você encontrou falhas **manualmente**. No próximo, verá como **automatizar** parte da descoberta com o OWASP ZAP, e como interpretar os resultados sem cair em falsos positivos.

```text
Módulo 2:  SQL Injection (dado → banco)
Módulo 3:  XSS (dado → navegador) + Controle de acesso (permissão no servidor)
Módulo 4:  Automatizando a descoberta com OWASP ZAP
```
