# 2. Demonstração prática — XSS refletido e armazenado

> **Ambiente:** somente o laboratório do curso (ou instalação local própria). Nunca teste em sistemas de terceiros.

## 2.1 Objetivo da demonstração

Mostrar a **diferença entre o comportamento normal e o comportamento sob ataque** em duas telas, e identificar onde e por que a falha acontece. Usaremos `alert()` como **prova de conceito**: ele só comprova que o script executou, sem causar dano.

```text
Usuário → Aplicação → Página HTML → Navegador → Execução
```

## 2.2 Cenário

Uma loja de laboratório com duas funcionalidades:

```text
┌───────────────────────────────────┐   ┌───────────────────────────────────┐
│  BUSCA                            │   │  AVALIAÇÕES DO PRODUTO            │
│  [ camiseta        ] [ Buscar ]   │   │  Nome:   [______________]         │
│                                   │   │  Comentário:                      │
│  Resultados para: camiseta        │   │  [____________________]           │
│                                   │   │            [ Enviar ]             │
└───────────────────────────────────┘   │  Maria: Gostei muito!             │
                                        │  João:  Chegou rápido.            │
                                        └───────────────────────────────────┘
```

Requisições visíveis nas DevTools (aba *Network*):

```http
GET /busca?q=camiseta HTTP/1.1
Host: laboratorio.local
```

```http
POST /avaliacoes HTTP/1.1
Host: laboratorio.local
Content-Type: application/x-www-form-urlencoded

nome=Maria&comentario=Gostei+muito%21
```

## 2.3 Parte A — Comportamento normal

Entenda o comportamento esperado antes de testar a falha.

| Teste | Entrada | Resultado esperado |
|---|---|---|
| 1 | busca: `camiseta` | "Resultados para: camiseta" |
| 2 | busca: `bolsa & mochila` | texto exibido como digitado |
| 3 | comentário: `Ótimo produto!` | comentário listado na página |

### O que acontece por trás

O servidor monta o HTML assim:

```html
<h2>Resultados para: camiseta</h2>
```

O navegador mostra o texto. Até aqui, tudo certo.

## 2.4 Parte B — Demonstrando a vulnerabilidade

### Teste 1 — A pergunta-chave: o navegador interpreta o que eu digito?

Digite na busca: `<b>teste</b>`

**Hipótese:** se a aplicação insere o texto sem tratar, o navegador interpretará a tag.

```html
<h2>Resultados para: <b>teste</b></h2>
```

**Resultado:** a palavra "teste" aparece em **negrito**, e não com os sinais `<b>` visíveis.

**Por que isso é um sinal importante?** Uma aplicação correta mostraria exatamente `<b>teste</b>` como texto. O negrito prova que a entrada **foi interpretada como HTML**. É um teste **inofensivo** e muito usado para confirmar a falha antes de qualquer outra coisa.

### Teste 2 — XSS refletido: executar JavaScript

Digite na busca: `<script>alert('XSS')</script>`

HTML montado:

```html
<h2>Resultados para: <script>alert('XSS')</script></h2>
```

**Resultado:** uma janelinha com "XSS" aparece. **Prova de conceito concluída**: um texto digitado executou código no navegador.

> Nota: alguns navegadores bloqueiam `<script>` inserido dinamicamente em certos cenários. Se não funcionar, use o teste 3. Isso **não** significa que o site é seguro, apenas que aquele vetor específico não funcionou.

### Teste 3 — Sem a tag `<script>`

Digite na busca: `<img src=x onerror="alert('XSS')">`

HTML montado:

```html
<h2>Resultados para: <img src=x onerror="alert('XSS')"></h2>
```

O navegador tenta carregar a imagem `x`, **falha**, e dispara o evento `onerror`, que executa o JavaScript. Isso mostra por que "bloquear a palavra script" **não é defesa**.

### Teste 4 — Transformando em um link malicioso (refletido)

Como a busca usa `GET`, o ataque cabe em uma URL:

```text
http://laboratorio.local/busca?q=%3Cimg%20src%3Dx%20onerror%3D%22alert(1)%22%3E
```

O atacante envia esse link para a vítima. Ao clicar, o script roda **no navegador dela**, dentro do site legítimo. O texto digitado nunca ficou guardado no servidor: foi apenas "refletido".

### Teste 5 — XSS armazenado

No formulário de avaliações:

- **Nome:** `Visitante`
- **Comentário:** `<img src=x onerror="alert('XSS armazenado')">`

O servidor **grava** o comentário no banco. A partir daí, **cada pessoa** que abrir a página de avaliações executa o script, sem clicar em nada.

```text
Atacante ──▶ grava comentário ──▶ banco de dados
                                      │
   Maria abre a página ◀──────────────┤  alert
   João abre a página  ◀──────────────┤  alert
   Admin abre a página ◀──────────────┘  alert (com poder de administrador!)
```

### Resumo visual: normal x ataque

```text
NORMAL
  entrada:  camiseta
  HTML:     <h2>Resultados para: camiseta</h2>
  navegador: mostra o texto

ATAQUE
  entrada:  <img src=x onerror="alert(1)">
  HTML:     <h2>Resultados para: <img src=x onerror="alert(1)"></h2>
  navegador: cria uma imagem, ela falha, executa o JavaScript
```

## 2.5 Parte C — Do alert ao impacto real

O `alert` é só prova. Veja o que o **mesmo ponto de injeção** permitiria:

| Payload (conceito) | O que faria |
|---|---|
| Script que lê `document.cookie` | Obter cookie de sessão **não protegido** por `HttpOnly` |
| Script que cria um `<form>` falso na página | Phishing com a URL e o certificado do site legítimo |
| Script que chama `fetch('/api/perfil', {method:'POST', ...})` | Alterar dados da vítima sem que ela saiba |
| Script que altera `document.body.innerHTML` | Pichação / desinformação |

> **Demonstre o conceito sem exfiltrar dados.** Em aula, basta mostrar `alert(document.domain)` (prova que o script roda **no domínio do site**) e discutir o que seria possível. Não é preciso (nem permitido fora do laboratório) construir coleta de dados reais.

Um bom indicador da gravidade é `alert(document.domain)`: ele mostra que o código roda com a **origem do site legítimo**.

### Registrando a evidência

```text
Título:       XSS refletido na busca e XSS armazenado nas avaliações
Local:        GET /busca?q=  e  POST /avaliacoes (campo "comentario")
Categoria:    OWASP Top 10 — Injection (XSS)
Evidência:    entrada <img src=x onerror=alert(document.domain)> executou JavaScript
Impacto:      Execução de script no navegador de outros usuários,
              possível sequestro de sessão e phishing
Severidade:   Alta (armazenado) / Média-alta (refletido)
Correção:     Codificação de saída (output encoding) por contexto + CSP + HttpOnly
```

## 2.6 Como o aluno enxerga isso no navegador

1. Abra as **DevTools** (F12) → aba **Elements** (Elementos).
2. Compare o **código-fonte** da página (Ctrl+U) com o **DOM** renderizado.
3. Procure o ponto onde o seu texto apareceu: está dentro de uma tag que você criou?
4. Na aba **Network**, veja se o texto vem **dentro** do HTML da resposta (refletido/armazenado) ou se é inserido depois por JavaScript (DOM).
5. Em **Application → Cookies**, veja se o cookie de sessão tem a marca **HttpOnly**.

Perguntas para observar:

- O texto digitado aparece **escapado** (`&lt;b&gt;`) ou **cru** (`<b>`) no código-fonte?
- O script executou assim que a página carregou, ou após uma ação?
- O cookie de sessão é visível em `document.cookie`?

## 2.7 Pontos de atenção na demonstração

- O objetivo é **entender e corrigir**, não "atacar".
- A falha **não está no campo de busca**: está no **código que monta o HTML**.
- O XSS armazenado também precisa ser **limpo**: após o teste, apague o comentário malicioso do banco do laboratório.

## Fixando

1. Por que testar `<b>teste</b>` antes de testar `<script>`?
2. Por que `<img src=x onerror=...>` funciona mesmo que o site bloqueie a palavra `script`?
3. Qual é a diferença, para a vítima, entre o teste 4 (refletido) e o teste 5 (armazenado)?
4. O que `alert(document.domain)` prova?

<details>
<summary>Respostas</summary>

1. Porque é inofensivo e confirma que a entrada é interpretada como HTML, antes de tentar executar código.
2. Porque o JavaScript é executado pelo atributo de evento `onerror`, sem precisar da tag `<script>`.
3. No refletido a vítima precisa clicar em um link; no armazenado basta abrir a página.
4. Que o script executa na origem do site legítimo, com os mesmos privilégios dele.
</details>
