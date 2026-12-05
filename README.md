# 🎟️ Ticket Mania

API REST de venda de ingressos desenvolvida com **Java e Spring Boot**, projetada para lidar com alta concorrência. O sistema garante a integridade do estoque mesmo quando centenas de usuários tentam comprar o último ingresso simultaneamente, evitando vendas duplicadas (*overselling*).

O principal desafio do projeto é garantir que, diante de múltiplas requisições concorrentes, apenas uma compra seja efetivada para um ingresso disponível.

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Database-336791)
![Docker](https://img.shields.io/badge/Docker-Containerized-2496ED)
![JWT](https://img.shields.io/badge/Security-JWT-black)
![Tests](https://img.shields.io/badge/Tests-JUnit%205-green)

---

## 📌 Principais características

- **Controle de concorrência:** utilização de mecanismos de bloqueio no PostgreSQL para impedir que múltiplas transações reservem o mesmo ingresso.
- **Gerenciamento de pedidos:** criação e acompanhamento de pedidos com diferentes estados.
- **Reserva com expiração:** pedidos não pagos após 15 minutos são cancelados automaticamente, liberando os ingressos para novas compras.
- **Autenticação e autorização:** Spring Security com JWT assinado utilizando RSA256.
- **Controle de acesso por perfil:** usuários comuns (`ROLE_USER`) e administradores (`ROLE_ADMIN`).
- **Gerenciamento de eventos:** operações de criação, consulta, atualização e remoção de eventos.
- **Gerenciamento de ingressos:** geração em lote, alteração de preços e controle de disponibilidade.
- **Migrações de banco de dados:** versionamento do schema utilizando Flyway.
- **Documentação da API:** Swagger UI com documentação interativa dos endpoints.
- **Testes automatizados:** testes unitários e de concorrência.
- **Teste de carga:** utilização do k6 para simular 500 usuários disputando um único ingresso.

## 🏗️ Arquitetura e fluxo de compra

O principal desafio de engenharia do Ticket Mania é garantir a consistência do estoque durante operações concorrentes.

O fluxo de compra foi desenvolvido considerando o controle transacional do PostgreSQL, evitando que duas requisições concluam a reserva do mesmo ingresso.

### Fluxo de compra

```text
Cliente
   |
   | POST /api/v1/orders
   v
OrderService
   |
   v
OrderTransactionalService
   |
   | 1. Validação do evento e dos dados
   | 2. Controle de concorrência no PostgreSQL
   | 3. Seleção dos ingressos disponíveis
   | 4. Criação do pedido (PENDING)
   | 5. Reserva dos ingressos
   |
   v
Pedido criado
   |
   | Pagamento confirmado
   v
OrderPaymentService
   |
   | Order -> COMPLETED
   | Tickets -> SOLD
   |
   v
Compra concluída
```

### Ciclo de vida

| Entidade | Estados |
|---|---|
| Ingresso (`Ticket`) | `AVAILABLE` → `RESERVED` → `SOLD` |
| Pedido (`Order`) | `PENDING` → `COMPLETED` / `CANCELLED` / `FAILED` |

Caso um pedido permaneça pendente por mais de 15 minutos, um processo agendado identifica a reserva expirada, cancela o pedido e disponibiliza novamente os ingressos.

> **Observação:** a confirmação de pagamento é simulada através de um endpoint específico. A integração com um gateway de pagamento real não está implementada.

## 🛠️ Tecnologias utilizadas

| Categoria | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot |
| API | Spring Web MVC |
| Persistência | Spring Data JPA / Hibernate |
| Banco de dados | PostgreSQL |
| Migrações | Flyway |
| Segurança | Spring Security |
| Autenticação | JWT / RSA256 |
| Mapeamento | MapStruct |
| Testes | JUnit 5 / Mockito |
| Banco de testes | H2 |
| Teste de carga | k6 |
| Containerização | Docker / Docker Compose |
| Documentação | Swagger / OpenAPI |
| Build | Gradle |

## 📐 Organização do projeto

O projeto está organizado por módulos de domínio, buscando separar responsabilidades e facilitar a manutenção e evolução da aplicação.

```text
src/main/java/.../ticket_mania
│
├── catalog/
│   └── Eventos e gerenciamento do catálogo
│
├── order/
│   └── Pedidos, ingressos, pagamentos e expiração
│
├── user/
│   └── Usuários, autenticação e gerenciamento de perfis
│
├── core/
│   └── Segurança, exceções e configurações globais
│
└── mapper/
    └── Mapeamento de objetos com MapStruct

src/main/resources/
└── db/migration/
    └── Migrações versionadas do Flyway

src/test/
└── Testes automatizados

compose.yaml
└── Configuração dos containers

benchmark.js
└── Teste de carga com k6
```

## 🚀 Executando localmente

### Pré-requisitos

- JDK 21
- Docker
- Docker Compose

### 1. Clonar o repositório

```bash
git clone https://github.com/rafaelsalmeida-dev/ticket-mania.git

cd ticket-mania
```

### 2. Gerar as chaves RSA

A aplicação utiliza um par de chaves RSA para assinatura e validação dos tokens JWT.

Como as chaves privadas não são versionadas no Git, é necessário gerá-las localmente.

Na raiz do projeto, execute:

```bash
# Gerar chave privada
openssl genpkey \
  -algorithm RSA \
  -pkeyopt rsa_keygen_bits:2048 \
  -out src/main/resources/private_key.pem

# Gerar chave pública
openssl rsa \
  -pubout \
  -in src/main/resources/private_key.pem \
  -out src/main/resources/public_key.pem
```

As chaves devem estar localizadas em:

```text
src/main/resources/
├── private_key.pem
└── public_key.pem
```

### 3. Subir a aplicação

```bash
docker compose up -d --build
```

A API estará disponível em:

```text
http://localhost:8080
```

As migrações do Flyway são executadas durante a inicialização da aplicação.

### 4. Acessar a documentação

Com a aplicação em execução:

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

## 📖 Documentação da API

A documentação interativa foi desenvolvida utilizando Swagger UI e OpenAPI.

Ela permite visualizar os endpoints disponíveis, consultar os contratos das requisições e respostas e executar operações diretamente pela interface.

### Swagger UI

**Visão geral da documentação**

![Swagger UI - Visão geral](docs/images/swagger-overview.png)

> Adicione aqui um print da página inicial do Swagger.

**Autenticação**

![Swagger UI - Autenticação](docs/images/swagger-auth.png)

> Adicione aqui um print dos endpoints de autenticação.

**Eventos e ingressos**

![Swagger UI - Eventos](docs/images/swagger-events.png)

> Adicione aqui um print dos endpoints de eventos e ingressos.

**Pedidos**

![Swagger UI - Pedidos](docs/images/swagger-orders.png)

> Adicione aqui um print dos endpoints de pedidos e compras.

## 🔐 Endpoints

Base URL:

```text
/api/v1
```

### Autenticação

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| POST | `/auth/register` | Público | Cadastro de usuário |
| POST | `/auth/login` | Público | Autenticação e geração de JWT |

### Eventos e ingressos

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| GET | `/events` | Público | Lista eventos com paginação |
| GET | `/events/search/{name}` | Público | Busca eventos por nome |
| POST | `/events` | Admin | Cria um evento |
| PUT | `/events/{id}` | Admin | Atualiza um evento |
| DELETE | `/events/{id}` | Admin | Remove um evento |
| POST | `/events/{id}/tickets` | Admin | Gera ingressos em lote |
| PUT | `/events/{eventId}/tickets/{type}` | Admin | Atualiza preços dos ingressos disponíveis |
| DELETE | `/events/{eventId}/tickets/{type}` | Admin | Remove ingressos disponíveis |

### Pedidos

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| POST | `/orders` | Autenticado | Cria um pedido |
| GET | `/orders/me` | Autenticado | Consulta os próprios pedidos |
| GET | `/orders/{orderId}` | Autenticado | Consulta detalhes de um pedido |
| PATCH | `/orders/mock-success/{orderId}` | Autenticado | Simula a aprovação do pagamento |

### Usuários

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| PATCH | `/users/{id}/role` | Admin | Altera o perfil de um usuário |

## 🧪 Testes automatizados

Os testes automatizados foram desenvolvidos utilizando JUnit 5 e Mockito.

A suíte contempla testes de regras de negócio e comportamento dos principais serviços da aplicação.

```bash
./gradlew test
```

Entre os cenários contemplados estão:

- Autenticação e autorização.
- Criação e gerenciamento de eventos.
- Gerenciamento de ingressos.
- Criação e consulta de pedidos.
- Confirmação de pagamentos.
- Expiração automática de reservas.
- Controle de concorrência nas compras.


## ⚡ Testes de carga e concorrência

Para avaliar o comportamento da aplicação sob concorrência, foi desenvolvido um benchmark utilizando **k6**, simulando 500 usuários tentando adquirir ingressos simultaneamente.

O objetivo é verificar a integridade do estoque, garantindo que a quantidade de ingressos reservados nunca ultrapasse a quantidade disponível.

### Cenário 1: 500 usuários disputando 1 ingresso

| Métrica | Resultado |
|---|---:|
| Usuários virtuais | 500 |
| Ingressos disponíveis | 1 |
| Compras realizadas | 1 |
| Compras rejeitadas (409) | 499 |
| Status inesperados | 0 |
| Checks aprovados | 100% |
| Latência média | 611,1 ms |
| Latência p95 | 982,25 ms |

**Resultado:** apenas uma requisição conseguiu reservar o ingresso. As outras 499 foram rejeitadas por indisponibilidade de estoque.

### Cenário 2: 500 usuários disputando 50 ingressos

| Métrica | Resultado |
|---|---:|
| Usuários virtuais | 500 |
| Ingressos disponíveis | 50 |
| Compras realizadas | 50 |
| Compras rejeitadas (409) | 338 |
| Respostas inesperadas | 112 |
| Checks aprovados | 77,6% |
| Latência média | 249,2 ms |

**Resultado:** as 50 reservas esperadas foram realizadas, mas 112 requisições retornaram respostas HTTP diferentes dos status esperados (201 ou 409). Esse cenário permanece sob investigação.

### Executando o benchmark

Com a aplicação e o banco de dados em execução:

```bash
k6 run benchmark.js
```

Os testes permitem avaliar o comportamento da API diante de picos de tráfego, observar a latência das requisições e investigar possíveis limitações no processamento concorrente.

## ⚙️ Configuração

As principais configurações da aplicação estão centralizadas em:

```text
src/main/resources/application.properties
```

As configurações de conexão com o banco de dados e segurança podem ser ajustadas conforme o ambiente de execução.

As chaves privadas e demais credenciais não devem ser versionadas no repositório.

## 🔮 Possíveis evoluções

Algumas funcionalidades que podem ser exploradas em versões futuras:

- Integração com gateway de pagamento real.
- Implementação de notificações por e-mail.
- Observabilidade e monitoramento da aplicação.
- Evolução da estratégia de testes de carga.
- Melhorias de escalabilidade e distribuição da aplicação.

---

## 👨‍💻 Autor

**Rafael Souza de Almeida**

Desenvolvedor de Software | Java | Spring Boot | Python

- GitHub: [rafaelsalmeida-dev](https://github.com/rafaelsalmeida-dev)
- LinkedIn: [www.linkedin.com/in/rafael-almeida-a17064322](www.linkedin.com/in/rafael-almeida-a17064322)

Projeto desenvolvido com o objetivo de estudar e aplicar conceitos de desenvolvimento backend, arquitetura de software, segurança, concorrência e consistência de dados.