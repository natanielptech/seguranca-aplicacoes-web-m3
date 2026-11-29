# Módulo 3 — XSS e Falhas de Controle de Acesso

**Carga horária:** 4 horas
**Pré-requisito:** Módulo 2 (OWASP Top 10, SQL Injection, consultas parametrizadas)

> **Aviso:** todas as técnicas deste módulo devem ser praticadas **somente** no laboratório do curso ou em ambientes próprios. Testar sistemas de terceiros sem autorização é crime.

---

## O que você vai aprender

Ao final deste módulo você será capaz de:

- explicar **por que** o XSS acontece (o navegador interpreta dado como código) e relacioná-lo com o SQL Injection;
- diferenciar XSS **refletido**, **armazenado** e **baseado em DOM**;
- reconhecer código vulnerável a XSS e demonstrar o problema em ambiente controlado;
- corrigir XSS com **codificação de saída** (*output encoding*) e aplicar defesas em camadas (CSP, cookies `HttpOnly`, sanitização);
- diferenciar **autenticação** de **autorização**;
- identificar e explorar, no laboratório, falhas de controle de acesso: **IDOR**, escalonamento horizontal e vertical e acesso forçado a funções administrativas;
- corrigir essas falhas validando a autorização **no servidor**, a cada requisição;
- provar com um reteste que a correção funcionou.

## Como estudar

Cada tópico segue o mesmo ciclo do módulo 2:

```text
CONCEITO → EXEMPLO → DEMONSTRAÇÃO → ANÁLISE DO CÓDIGO → CORREÇÃO → RETESTE → LABORATÓRIO
```

## Roteiro (4 horas)

| # | Arquivo | Conteúdo | Tempo |
|---|---|---|---:|
| 1 | [01-xss-conceitos.md](01-xss-conceitos.md) | O que é XSS, por que acontece, tipos e impactos | 40 min |
| 2 | [02-xss-demonstracao-pratica.md](02-xss-demonstracao-pratica.md) | Busca e comentários vulneráveis: normal x ataque | 35 min |
| 3 | [03-xss-analise-codigo-e-correcao.md](03-xss-analise-codigo-e-correcao.md) | Código inseguro, codificação de saída, CSP, cookies, reteste | 40 min |
| 4 | [04-controle-de-acesso-conceitos.md](04-controle-de-acesso-conceitos.md) | Autenticação x autorização, IDOR, escalonamento, tipos de falha | 40 min |
| 5 | [05-controle-de-acesso-demonstracao-e-correcao.md](05-controle-de-acesso-demonstracao-e-correcao.md) | Pedidos e área admin vulneráveis, correção e reteste | 45 min |
| 6 | [06-laboratorio-e-exercicios.md](06-laboratorio-e-exercicios.md) | Laboratório guiado, exercícios e gabarito | 30 min |
| 7 | [07-resumo-e-glossario.md](07-resumo-e-glossario.md) | Resumo, checklist, glossário, referências | 10 min |
| 8 | [08-laboratorio-java-xss.md](08-laboratorio-java-xss.md) | Projeto Java/Spring Boot de XSS com interface visual ([Java 25](laboratorio-xss), [Java 17](laboratorio-xss-java17)) | extra |

## Mapa do módulo

```text
                    OWASP Top 10
                         │
          ┌──────────────┴──────────────┐
          ▼                             ▼
  Injection (XSS)              Broken Access Control
  "o NAVEGADOR executa         "o SERVIDOR deixa quem
   o que era só dado"           não pode, fazer"
          │                             │
   ┌──────┼──────┐               ┌──────┼──────┐
   ▼      ▼      ▼               ▼      ▼      ▼
Conceito Demo  Correção       Conceito Demo  Correção
          (output encoding)            (autorização no servidor)
                 │                             │
                 └──────────► Reteste ◄────────┘
```

## A ideia que conecta os dois temas

| Falha | Erro de raciocínio do programador |
|---|---|
| SQL Injection | "o texto que veio do usuário é só um valor" |
| **XSS** | "o texto que veio do usuário é só um texto para mostrar" |
| **Controle de acesso** | "se o botão não aparece na tela, o usuário não consegue chamar" |

Nos três casos, a aplicação **confia no cliente**. O módulo todo gira em torno de uma regra: **nunca confie em nada que venha do navegador**.
