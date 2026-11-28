# 1. XSS (Cross-Site Scripting) — Conceitos

## 1.1 Revisão: de onde viemos

No módulo 2 vimos o SQL Injection:

```text
SQL Injection:  dado do usuário  →  interpretado pelo BANCO DE DADOS como comando
```

O XSS repete o mesmo raciocínio, mudando só **quem interpreta**:

```text
XSS:            dado do usuário  →  interpretado pelo NAVEGADOR como código (HTML/JavaScript)
```

## 1.2 Uma revisão rápida: HTML e JavaScript

O navegador recebe do servidor um texto HTML e o transforma em página:

```html
<h1>Olá, Maria</h1>
<p>Bem-vinda de volta.</p>
```

Duas coisas importam aqui:

- `<` e `>` delimitam **marcações (tags)**, que dizem ao navegador *o que fazer*;
- a tag `<script>` (e atributos como `onclick`, `onerror`) faz o navegador **executar JavaScript**.

JavaScript na página pode: ler e alterar o conteúdo, ler cookies (se não forem `HttpOnly`), enviar requisições em nome do usuário e redirecionar para outro site.

## 1.3 O que é XSS?

**Cross-Site Scripting (XSS)** é uma vulnerabilidade em que a aplicação inclui **dados não confiáveis** na página sem tratá-los, permitindo que um atacante faça o navegador de **outra pessoa** executar um script.

### Analogia: o mural da escola

Imagine um mural onde qualquer aluno pode pregar um recado, e o diretor lê em voz alta **tudo** que está no mural, inclusive instruções.

Um aluno prega: *"Atenção, todos devem entregar a carteira ao fundo da sala."* O diretor, sem separar **recado** de **ordem**, executa.

```text
Dado    → "o que mostrar" (um nome, um comentário, um termo de busca)
Código  → "o que executar" (<script>, onerror=...)

XSS = o dado é tratado como código pelo navegador da vítima.
```

### Por que "Cross-Site"?

O nome é histórico. O ponto importante: o script malicioso **roda dentro do site legítimo**, com os **mesmos privilégios** do site. Para o navegador, o script veio do próprio site, então ele confia.

## 1.4 Como o dado chega ao navegador da vítima

```text
┌──────────┐  1. envia dado malicioso   ┌────────────┐
│ Atacante │ ─────────────────────────▶ │ Aplicação  │
└──────────┘  (busca, comentário, URL)  └─────┬──────┘
                                              │ 2. monta a página
                                              │    com o dado, SEM tratar
                                              ▼
┌──────────┐  4. script executa         ┌────────────┐
│  Vítima  │ ◀───────────────────────── │ Navegador  │
└──────────┘     no contexto do site    └────────────┘
                                         3. recebe HTML e
                                            interpreta tudo
```

O risco está no passo **2**: a aplicação mistura o dado com o HTML.

## 1.5 Código que gera XSS (visão geral)

A forma insegura é **concatenar a entrada dentro do HTML**:

```java
String html = "<p>Você buscou por: " + termo + "</p>";
```

Com `termo = camiseta`:

```html
<p>Você buscou por: camiseta</p>
```

Com `termo = <b>oi</b>`:

```html
<p>Você buscou por: <b>oi</b></p>
```

O navegador **não** mostra `<b>oi</b>` como texto: ele **interpreta a tag** e renderiza "oi" em negrito. Se o usuário consegue injetar `<b>`, consegue injetar `<script>`. Essa é a prova de que o dado virou código.

## 1.6 Os três tipos de XSS

### a) XSS Refletido (*Reflected*)

O dado malicioso vem **na própria requisição** (geralmente na URL) e é **devolvido na resposta**. Nada é guardado.

```text
Atacante cria um link malicioso
        │
        ▼
Vítima clica no link  ──▶  Servidor "reflete" o parâmetro na página  ──▶  script executa
```

- Exige que a vítima **clique em um link** (e-mail, mensagem, rede social).
- Típico de: campos de busca, páginas de erro, parâmetros de URL.

### b) XSS Armazenado (*Stored*)

O dado malicioso é **gravado no servidor** (banco de dados) e exibido depois para **qualquer usuário** que abrir a página.

```text
Atacante envia comentário malicioso ──▶ banco de dados
                                            │
                  qualquer visitante abre a página de comentários
                                            ▼
                               script executa para TODOS
```

- É o mais perigoso: **não exige clique**, atinge muitas pessoas.
- Típico de: comentários, avaliações, perfis, nomes de usuário, mensagens de chat.

### c) XSS baseado em DOM (*DOM-based*)

A falha está no **JavaScript do próprio navegador**, que lê um dado (URL, `location.hash`) e o insere na página de forma insegura. O servidor pode nem participar.

```javascript
// vulnerável: lê da URL e injeta como HTML
document.getElementById("saudacao").innerHTML = location.hash.substring(1);
```

### Comparativo

| | Refletido | Armazenado | DOM |
|---|---|---|---|
| Onde o dado fica | Na requisição | No banco/servidor | No navegador |
| Atinge | Quem clicar no link | Todos que abrirem a página | Quem abrir o link |
| Precisa de clique? | Sim | Não | Sim |
| Onde está a falha | Código do servidor | Código do servidor | JavaScript do cliente |
| Gravidade típica | Média/alta | **Alta** | Média/alta |

## 1.7 Qual é o impacto de um XSS?

O script roda **como se fosse o site**, então pode fazer o que o usuário logado faz:

| Ação do script | Impacto |
|---|---|
| Ler cookies/tokens acessíveis ao JavaScript | **Sequestro de sessão** |
| Enviar requisições (transferir, alterar e-mail/senha) | Ações em nome da vítima |
| Alterar a página (formulário de login falso) | **Phishing** dentro do site legítimo |
| Registrar teclas digitadas | Roubo de credenciais |
| Redirecionar para site malicioso | Malware, fraude |
| Pichar/modificar o conteúdo | Dano à imagem |

> Um XSS armazenado em uma página vista por um **administrador** é especialmente grave: o script roda com o poder dele. É aqui que XSS e controle de acesso (tópicos 4 e 5) se encontram.

## 1.8 Entendendo o contexto: o mesmo dado, locais diferentes

A defesa correta **depende de onde** o dado é colocado na página. Cada local tem seus caracteres "perigosos":

| Contexto | Exemplo | Por que é perigoso |
|---|---|---|
| Corpo do HTML | `<p>DADO</p>` | `<` abre uma tag |
| Atributo HTML | `<input value="DADO">` | `"` fecha o atributo e permite `onfocus=...` |
| JavaScript | `<script>var x = 'DADO';</script>` | `'` fecha o texto e abre código |
| URL | `<a href="DADO">` | `javascript:...` executa código |
| CSS | `style="color: DADO"` | expressões e URLs maliciosas |

> Por isso **"remover as tags"** ou **"trocar só o `<`"** não é uma defesa confiável. A defesa correta é a **codificação de saída para o contexto certo** (tópico 3).

## 1.9 Mitos comuns

| Mito | Realidade |
|---|---|
| "Só `<script>` é perigoso" | `<img onerror=...>`, `<svg onload=...>`, `javascript:` e dezenas de outras formas executam código |
| "Validar no JavaScript do formulário resolve" | O atacante **não usa o formulário**: envia a requisição direto |
| "Mostrar só para usuários logados protege" | O atacante também pode estar logado, ou atacar quem está |
| "Meu site é pequeno, ninguém ataca" | Ataques são automatizados e atingem qualquer alvo |
| "Meu framework já protege tudo" | Protege **por padrão**; basta um `th:utext` ou `innerHTML` para abrir a brecha |

## 1.10 Onde o XSS aparece no OWASP Top 10

Na edição 2021, o XSS foi incluído na categoria **A03 — Injection**. Na edição de 2025 a numeração e a organização foram revistas; confira a lista vigente em <https://owasp.org/Top10/>. O conceito permanece: **dados não confiáveis interpretados como código**.

## Fixando

1. Qual a diferença entre o "intérprete" no SQL Injection e no XSS?
2. Por que o XSS armazenado costuma ser mais grave que o refletido?
3. Se o usuário digita `<b>oi</b>` e a página mostra "oi" em negrito, o que isso revela sobre a aplicação?
4. Por que validar o formulário no JavaScript não impede o XSS?
5. Cite três ações que um script malicioso pode fazer no navegador da vítima.

<details>
<summary>Respostas</summary>

1. No SQLi o intérprete é o banco de dados; no XSS é o navegador.
2. Porque fica gravado, atinge todos que abrirem a página e não exige que a vítima clique em um link.
3. Que o texto foi inserido no HTML sem tratamento: o navegador o interpretou como marcação (dado virou código).
4. Porque o atacante envia a requisição diretamente ao servidor, sem passar pelo formulário.
5. Por exemplo: ler cookies/tokens, enviar requisições em nome da vítima, alterar a página (phishing), registrar teclas, redirecionar.
</details>
