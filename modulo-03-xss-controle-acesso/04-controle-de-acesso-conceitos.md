# 4. Controle de Acesso — Conceitos

## 4.1 Por que este tema vem logo após o XSS?

O XSS e o SQL Injection são falhas de **injeção**: o problema está em **como o dado é interpretado**. A segunda parte deste módulo trata de uma falha de **natureza diferente**: o dado pode estar perfeitamente tratado e, ainda assim, a aplicação permitir que alguém faça **o que não deveria**.

```text
Injeção:         "o que o usuário ENVIA vira código"
Controle acesso: "o usuário FAZ algo que não tem permissão de fazer"
```

No OWASP Top 10 (edição 2021), **Broken Access Control** ocupa a **1ª posição (A01)**: é a categoria mais comum e mais encontrada em aplicações reais. Confira a edição vigente em <https://owasp.org/Top10/>.

## 4.2 Autenticação x Autorização

São dois conceitos diferentes, e confundi-los é a origem de muitas falhas.

| | Autenticação | Autorização |
|---|---|---|
| Pergunta | **Quem é você?** | **O que você pode fazer?** |
| Exemplo | Login com usuário e senha | Maria pode ver **os pedidos dela**, mas não os do João |
| Quando acontece | Uma vez (início da sessão) | **A cada requisição** |
| Falha típica | Senha fraca, sessão roubada | Acessar dados ou funções de outros |

### Analogia: o prédio comercial

```text
Autenticação  = a portaria confere o seu crachá  (você é a Maria da empresa X)
Autorização   = a catraca de cada andar decide se o seu crachá abre AQUELE andar

Falha de controle de acesso = a portaria confere o crachá,
                              mas todos os andares estão com a porta aberta.
```

> **Estar logado não significa estar autorizado.** Esta é a frase central do tópico.

## 4.3 O que é controle de acesso?

**Controle de acesso** é a regra que decide **quem pode acessar qual recurso e executar qual ação**. Uma falha de controle de acesso (*Broken Access Control*) ocorre quando essas regras **não são aplicadas** (ou são aplicadas só no cliente), permitindo que o usuário:

- veja dados de **outros usuários**;
- altere ou apague o que **não é dele**;
- execute funções reservadas a **perfis superiores** (como administrador).

## 4.4 Onde a regra precisa ser aplicada

```text
┌──────────┐   requisição   ┌──────────────┐   consulta   ┌────────────┐
│ Navegador│ ─────────────▶ │   Servidor   │ ───────────▶ │   Banco    │
└──────────┘                └──────────────┘              └────────────┘
 ❌ NÃO é aqui              ✅ É AQUI que a autorização
 (botão escondido,            precisa ser verificada,
  menu oculto, JS)            a CADA requisição
```

| Onde | É controle de acesso? |
|---|---|
| Esconder o botão "Excluir" no HTML | ❌ É só aparência (UX) |
| Esconder o menu "Admin" com JavaScript | ❌ O atacante chama a URL direto |
| Verificar o perfil **no servidor**, a cada chamada | ✅ Esse é o controle real |

> **Regra de ouro:** tudo que vem do cliente pode ser alterado. O que o cliente "não vê" ele ainda pode **pedir**.

## 4.5 Principais tipos de falha

### a) IDOR — *Insecure Direct Object Reference*

A aplicação usa um **identificador** vindo do cliente (um `id` na URL) para buscar um objeto e **não verifica se aquele objeto pertence ao usuário**.

```http
GET /pedidos/100      ← pedido da Maria (logada)
GET /pedidos/101      ← pedido do João... e a aplicação entrega!
```

É a falha mais clássica e mais fácil de encontrar: basta **mudar um número**. Também é chamada de **BOLA** (*Broken Object Level Authorization*) em APIs.

### b) Escalonamento horizontal de privilégios

Um usuário acessa recursos de **outro usuário do mesmo nível**.

```text
Maria (USER) ──▶ lê o pedido do João (USER)
```

O IDOR é a forma mais comum de escalonamento horizontal.

### c) Escalonamento vertical de privilégios

Um usuário acessa funções de um **nível superior**.

```text
Maria (USER) ──▶ executa uma função de ADMIN
```

### d) Acesso forçado (*Forced Browsing*) e falta de controle em funções

Funções "escondidas" que só estão protegidas por **não aparecerem no menu**:

```text
/admin/usuarios        (não há link, mas a URL responde a qualquer logado)
/admin/excluir?id=5
/api/relatorios/financeiro
```

Em APIs, é a falha **BFLA** (*Broken Function Level Authorization*): o endpoint existe e funciona para quem souber o caminho.

### e) Parâmetros e dados controlados pelo cliente (*Mass Assignment*)

A aplicação aceita campos que o cliente **não deveria poder definir**:

```http
POST /perfil
{"nome": "Maria", "email": "maria@x.com", "role": "ADMIN"}   ← "role" não deveria vir do cliente
```

### f) Manipulação de métodos HTTP

A regra protege `GET /admin/usuarios`, mas esquece de proteger `POST` ou `DELETE` na mesma rota.

### g) Dados sensíveis em tokens, cookies e campos ocultos

```html
<input type="hidden" name="perfil" value="USER">     <!-- o cliente edita o valor -->
```

Cookies como `perfil=USER` ou um token sem assinatura permitem trocar o perfil.

### Resumo dos tipos

| Tipo | Pergunta que o atacante faz | Exemplo |
|---|---|---|
| IDOR / BOLA | "E se eu trocar o ID?" | `/pedidos/101` |
| Horizontal | "Consigo ver o que é de outro usuário igual a mim?" | Pedido do João |
| Vertical | "Consigo executar uma função de admin?" | `/admin/...` |
| Acesso forçado / BFLA | "E se eu chamar essa URL diretamente?" | `/admin/usuarios` |
| Mass assignment | "E se eu mandar um campo extra?" | `"role":"ADMIN"` |
| Método HTTP | "E se eu usar outro verbo?" | `DELETE` sem checagem |

## 4.6 Por que essa falha é tão comum?

- **Não gera erro:** a aplicação funciona perfeitamente. Nenhum teste de "o que deve funcionar" a detecta.
- **Ferramentas automáticas enxergam pouco:** um scanner não sabe que o pedido 101 *não deveria* ser acessível por Maria. Exige **testes que entendam as regras de negócio**.
- **É responsabilidade de cada endpoint:** esquecer uma verificação em um único ponto já abre a falha.
- **Confiança no front-end:** "o botão não aparece" é tratado como se fosse segurança.

## 4.7 Impacto

| Observação | Impacto |
|---|---|
| Ler pedidos, dados pessoais de outros clientes | Quebra de **confidencialidade** (e LGPD) |
| Alterar ou cancelar pedidos de outros | Quebra de **integridade** |
| Executar função de admin | **Controle total** da aplicação |
| Um simples número alterado na URL | Baixíssimo custo, altíssimo impacto |

> **LGPD:** acesso indevido a dados pessoais de outros usuários é um incidente de segurança que pode gerar obrigações de comunicação e sanções. Segurança de aplicação e conformidade andam juntas.

## 4.8 Princípios de um bom controle de acesso

| Princípio | Significado |
|---|---|
| **Negar por padrão** (*deny by default*) | Se não há regra explícita permitindo, **bloqueia** |
| **Privilégio mínimo** | Cada usuário recebe só o acesso necessário |
| **Verificar no servidor, a cada requisição** | Nunca confiar em UI, cookie editável ou campo oculto |
| **Verificar o dono do recurso** | Não basta estar logado: o objeto precisa ser **dele** |
| **Centralizar** | Uma única camada de autorização, não `if` espalhados |
| **Identificadores imprevisíveis** | UUID dificulta adivinhar, mas **não substitui** a verificação |
| **Registrar tentativas negadas** | Logs ajudam a detectar ataque em andamento |

> **Atenção:** trocar `id` sequencial por UUID **não corrige** o IDOR; só dificulta a adivinhação. Se alguém obtiver o UUID (link compartilhado, log, resposta de outra API), o acesso continua aberto. A correção é **verificar a autorização**.

## 4.9 Como isso se relaciona com o XSS

```text
XSS em página vista pelo ADMIN
        │
        ▼
O script roda com o poder do admin  ──▶  chama /admin/excluir  ──▶  escalonamento de privilégio
```

Um **XSS armazenado** transforma qualquer usuário em ponte para o perfil mais alto que abrir a página. Por isso as defesas em camadas são importantes: a falha de um tema agrava a do outro.

## Fixando

1. Qual a diferença entre autenticação e autorização? Dê um exemplo.
2. Por que esconder o botão "Excluir" não é controle de acesso?
3. O que é IDOR e como um atacante o descobre?
4. Qual a diferença entre escalonamento horizontal e vertical?
5. Trocar `id` sequencial por UUID corrige o IDOR? Explique.

<details>
<summary>Respostas</summary>

1. Autenticação confirma **quem** é o usuário (login); autorização decide **o que** ele pode fazer (Maria vê só os pedidos dela).
2. Porque o atacante pode chamar a URL/endpoint diretamente. A regra precisa ser verificada **no servidor**.
3. É acessar um objeto por um identificador vindo do cliente sem checar se pertence ao usuário. Descobre-se alterando o valor (`/pedidos/100` → `/pedidos/101`).
4. Horizontal: acessar dados de outro usuário do **mesmo nível**. Vertical: acessar funções de um **nível superior**.
5. Não. Só dificulta adivinhar; se o UUID vazar, o acesso continua aberto. É preciso **verificar a autorização**.
</details>
