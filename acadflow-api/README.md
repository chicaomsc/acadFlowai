# AcadFlow AI — API

Backend da plataforma AcadFlow AI, um SaaS acadêmico para orientação e produção de TCCs, dissertações e teses com suporte a IA.

## Stack

| Camada | Tecnologia |
|--------|-----------|
| Runtime | Java 25 |
| Framework | Spring Boot 4.0.6 / Spring Framework 7 |
| Banco de dados | PostgreSQL 16 |
| ORM / Migrações | Spring Data JPA + Flyway |
| Autenticação | JWT (stateless) |
| Exportação DOCX | Apache POI 5.3.0 |
| Exportação PDF | Gotenberg 8 (LibreOffice headless) |
| Build | Maven (Wrapper incluído) |
| Testes | JUnit 5 + Mockito + Testcontainers |

---

## Pré-requisitos

- Java 25+
- Docker e Docker Compose
- Maven (ou use o wrapper `./mvnw`)

---

## Subindo o ambiente local

```bash
# 1. Sobe PostgreSQL + Gotenberg
docker compose up -d

# 2. Roda a API
 SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
```

A API estará disponível em `http://localhost:8080`.

### Serviços Docker

| Serviço | Porta | Descrição |
|---------|-------|-----------|
| PostgreSQL 16 | `5434` | Banco principal (`acadflow_db`) |
| Gotenberg 8 | `3000` | Conversão DOCX → PDF via LibreOffice |

---

## Variáveis de ambiente

Todas têm valor padrão para desenvolvimento local. Configure via variável de ambiente ou arquivo `.env`.

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `SERVER_PORT` | `8080` | Porta da API |
| `DB_URL` | `jdbc:postgresql://localhost:5434/acadflow_db` | JDBC URL |
| `DB_USERNAME` | `acadflow` | Usuário do banco |
| `DB_PASSWORD` | `change-me-in-production` | Senha do banco |
| `JWT_SECRET` | *(dev-only)* | Chave de assinatura JWT (min. 32 chars) |
| `JWT_EXPIRATION` | `86400000` | Expiração do token em ms (24h) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Origins permitidas (separadas por vírgula) |
| `EXPORT_DIR` | `${tmpdir}/acadflow/exports` | Diretório para arquivos DOCX exportados |
| `FIGURES_DIR` | `${tmpdir}/acadflow/figures` | Diretório para imagens de figuras |
| `FIGURES_MAX_SIZE_MB` | `10` | Tamanho máximo de upload de figura |
| `GOTENBERG_URL` | `http://localhost:3000` | URL do serviço Gotenberg |
| `GOTENBERG_TIMEOUT_SECONDS` | `30` | Timeout para conversão PDF |
| `AI_PROVIDER` | `MOCK` | Provider de IA (`MOCK` ou `CLAUDE`) |
| `CLAUDE_API_KEY` | *(vazio)* | Chave da API Anthropic (obrigatória se `AI_PROVIDER=CLAUDE`) |
| `CLAUDE_BASE_URL` | `https://api.anthropic.com` | Base URL da API Claude |
| `CLAUDE_MODEL_HAIKU` | `claude-haiku-4-5-20251001` | Modelo Haiku (revisões rápidas) |
| `CLAUDE_MODEL_SONNET` | `claude-sonnet-4-6` | Modelo Sonnet (geração) |
| `AI_QUOTA_FREE_DAILY` | `5` | Limite diário de IA — plano FREE |
| `AI_QUOTA_FREE_MONTHLY` | `50` | Limite mensal de IA — plano FREE |
| `AI_QUOTA_PRO_DAILY` | `30` | Limite diário de IA — plano PRO |
| `AI_QUOTA_PRO_MONTHLY` | `500` | Limite mensal de IA — plano PRO |
| `RATE_LIMIT_MAX_REQUESTS` | `10` | Máximo de requisições por janela |
| `RATE_LIMIT_WINDOW_MS` | `60000` | Janela de rate limit em ms |

---

## Endpoints

Todas as rotas (exceto `/auth/**`) exigem header `Authorization: Bearer <token>`.

### Autenticação

| Método | Rota | Descrição |
|--------|------|-----------|
| `POST` | `/auth/register` | Cadastro de usuário |
| `POST` | `/auth/login` | Login — retorna JWT |

### Usuário

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/users/me` | Perfil do usuário autenticado |
| `PATCH` | `/users/me` | Atualiza nome do perfil |

### Projetos

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects` | Lista projetos do usuário |
| `POST` | `/projects` | Cria projeto (cria capítulos padrão ABNT) |
| `GET` | `/projects/{id}` | Detalhe do projeto |
| `GET` | `/projects/{id}/detail` | Detalhe completo (capítulos, refs, timeline) |
| `PATCH` | `/projects/{id}` | Atualiza metadados do projeto |
| `DELETE` | `/projects/{id}` | Soft delete |

### Capítulos

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/chapters` | Lista capítulos |
| `POST` | `/projects/{id}/chapters` | Cria capítulo |
| `PATCH` | `/projects/{id}/chapters/{chapterId}` | Atualiza capítulo |
| `DELETE` | `/projects/{id}/chapters/{chapterId}` | Remove capítulo |
| `POST` | `/projects/{id}/chapters/reorder` | Reordena capítulos |

### Referências Bibliográficas

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/references` | Lista referências |
| `POST` | `/projects/{id}/references` | Adiciona referência |
| `PATCH` | `/projects/{id}/references/{refId}` | Atualiza referência |
| `DELETE` | `/projects/{id}/references/{refId}` | Remove referência |

### Citações

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/citations` | Lista citações do projeto |
| `POST` | `/projects/{id}/citations` | Adiciona citação |
| `PATCH` | `/projects/{id}/citations/{citId}` | Atualiza citação |
| `DELETE` | `/projects/{id}/citations/{citId}` | Remove citação |

### Figuras

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/figures` | Lista figuras |
| `POST` | `/projects/{id}/figures` | Upload de figura (multipart) |
| `PATCH` | `/projects/{id}/figures/{figId}` | Atualiza legenda/posição |
| `DELETE` | `/projects/{id}/figures/{figId}` | Remove figura |

### Tabelas Acadêmicas

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/tables` | Lista quadros/tabelas |
| `POST` | `/projects/{id}/tables` | Cria quadro/tabela |
| `PATCH` | `/projects/{id}/tables/{tableId}` | Atualiza quadro/tabela |
| `DELETE` | `/projects/{id}/tables/{tableId}` | Remove quadro/tabela |

### Timeline

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/timeline` | Lista tarefas da timeline |
| `POST` | `/projects/{id}/timeline` | Cria tarefa |
| `PATCH` | `/projects/{id}/timeline/{taskId}` | Atualiza tarefa |
| `DELETE` | `/projects/{id}/timeline/{taskId}` | Remove tarefa |

### Exportação

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/export` | Download do DOCX formatado ABNT |
| `GET` | `/projects/{id}/export/status` | Status de prontidão para exportação |
| `GET` | `/projects/{id}/export/pdf` | Download do PDF (via Gotenberg) |

### IA

| Método | Rota | Descrição |
|--------|------|-----------|
| `GET` | `/projects/{id}/ai/status` | Quota de IA do usuário (diária/mensal) |
| `POST` | `/projects/{id}/ai/diagnose` | Diagnóstico estrutural do projeto (score 0–100, pontos fortes, lacunas, sugestões) |

---

## Banco de dados

Migrações gerenciadas pelo Flyway em `src/main/resources/db/migration/`.

| Versão | Descrição |
|--------|-----------|
| V1 | Tabela `users` |
| V2 | Tabela `projects` |
| V3 | Tabela `chapters` |
| V4 | Tabela `references` |
| V5 | Tabela `timeline_tasks` |
| V6 | Soft delete em projetos |
| V7 | Metadados acadêmicos em projetos |
| V8 | Tabela `citations` |
| V9 | Modo de exibição de citação |
| V10 | Correção de cascade em citações |
| V11 | Tabela `figures` |
| V12 | Template profile em projetos |
| V13 | Tabelas acadêmicas (quadros) |
| V14 | Hierarquia de capítulos |
| V15 | Tabelas de IA (`ai_sessions`, `ai_skill_logs`, `ai_quota_usage`, `ai_monthly_quota_usage`, `ai_feedback`) |

---

## Módulo de IA

A IA segue o padrão **Guided Skill** — a IA analisa e orienta, nunca escreve o trabalho pelo aluno.

- **Provider ativo**: configurado via `AI_PROVIDER` (`MOCK` em desenvolvimento, `CLAUDE` em produção)
- **Quota por plano**: FREE (5/dia, 50/mês) · PRO (30/dia, 500/mês)
- **Auditoria completa**: cada chamada gera `ai_session` + `ai_skill_log`
- **Guardrails**: prompt de sistema com 8 regras anti-fraude embutidas

### Skills disponíveis

| Skill | Status | Descrição |
|-------|--------|-----------|
| `DIAGNOSTIC` | Implementada | Diagnóstico estrutural (score, pontos fortes, lacunas, sugestões) |
| `ABNT_REVIEW` | Planejada | Revisão de formatação ABNT |
| `TEXT_REVIEW` | Planejada | Revisão de coesão e clareza |
| `OBJECTIVES` | Planejada | Sugestão de objetivos |
| `PROBLEM` | Planejada | Refinamento do problema de pesquisa |
| `JUSTIFICATION` | Planejada | Construção de justificativa |
| `REFERENCE_SEARCH` | Planejada | Busca de referências bibliográficas |

---

## Testes

```bash
# Roda todos os testes (unit + integração via Testcontainers)
./mvnw test
```

455 testes — unit tests com Mockito + testes de integração com PostgreSQL via Testcontainers.

---

## Exportação DOCX/PDF

O DOCX gerado segue **ABNT NBR 14724:2011**:
- Times New Roman 12pt, espaçamento 1,5, recuo 1,25cm
- Sumário automático com números de página
- Lista de figuras e lista de quadros
- Bookmarks e cross-references
- Capa, folha de rosto e elementos pré-textuais

A conversão para PDF é feita via **Gotenberg 8** (LibreOffice headless) através do endpoint `GET /projects/{id}/export/pdf`.
