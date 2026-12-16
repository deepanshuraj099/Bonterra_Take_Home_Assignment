# TODO: How the System Can Mature

**Supplementary. Nothing here is implemented.** Order within each section is the recommended order.

## 1. Business

| # | Step | Why this order |
|---|---|---|
| B1 | **Release approved money** (cancel, then refunds) | Today available funds only go down, so one wrong approval locks money for ever |
| B2 | **Audit view and possible-duplicate warning** | Staff can explain a balance, and see two similar pending requests |
| B3 | **Excel ingestion while live** | Removes double entry while the old spreadsheets are still in use |
| B4 | **Email notifications** | Managers learn of pending requests; finance of approved ones |
| B5 | **Dashboard** | Fund use over time, ageing of pending and unpaid requests |
| B6 | Fund periods, approval limits, second approver | Needs business rules first |
| B7 | Jira or Confluence | Only if staff already work there; neither suits the money record |

**B3, ingestion while live.** The reset command must never be reused for this, because it deletes history.

1. Upload into staging tables with a file hash; the same file twice does nothing.
2. Validate, then show a **preview** of additions, changes and conflicts.
3. A second person approves; apply the batch in one transaction, keyed by stable IDs.
4. Money changes become ledger entries, never overwrites. A change that would make available negative is rejected.
5. **Rollback** is a new compensating batch, refused if later approvals depend on the money. **Redo** is applying a corrected file as a new batch.

Open first: which system is the master for each field, and what happens to a row removed from the file.

**B4, email.** Write an outbox row in the same transaction as the change; a worker sends and retries it. A mail failure must never roll back or repeat a money action. Keep participant details out of the message body.

## 2. Technical

### Which model, and where

The **server calls no model** and should stay that way: rules and money stay deterministic. The model lives in the MCP client.

| Use | Starting point | Price per million tokens, input / output |
|---|---|---|
| Staff assistant that changes data | Claude Opus 5.5 (`claude-opus-5-5`) | $4 / $20 |
| Lower cost, once an evaluation shows it is good enough | Claude Sonnet 5.5 (`claude-sonnet-5-5`) | $2 / $10 |
| High-volume read-only work, such as daily queue summaries | Claude Haiku 5.5 (`claude-haiku-5-5`) | $0.10 / $0.50, prompts up to 100K tokens |

Prices are Anthropic's first-party rates from a reference dated 2026-11-03; check current pricing. MCP is not tied to one provider. Choose by testing on our own tasks, and agree data handling before any participant data reaches a provider.

### Restricting tool access per user

1. Sign-in with OAuth (identity).
2. **Server-side role and nonprofit checks on every call** (the only real control; already built).
3. List only the tools a role may use (less model confusion, not security).
4. Client-side allow-lists, and a confirmation prompt for every change.
5. Rate limits, audit of who called what, immediate revocation.

### Production

```mermaid
flowchart LR
  U[Staff] --> C[MCP client and model]
  C -- "HTTPS + token" --> G[Gateway: TLS, rate limit]
  C -. sign in .-> P[Identity provider]
  G --> S[MCP server instances]
  S --> DB[(Managed PostgreSQL)]
  S --> O[Logs, metrics, alerts]
```

Stateless instances where the transport allows it; the database holds the state and the locks. Upgrade to a supported Spring Boot line, deploy Flyway separately, keep secrets in a manager, test restores.

### Can the model hallucinate here?

**Yes.** The server protects the rules, not the user's intention.

| Risk | What already helps | To add |
|---|---|---|
| Invents an ID | NOT_FOUND, tenant scoping | |
| Wrong amount or format | strict validation | show amount and ask to confirm |
| **Picks the wrong participant**, especially with similar names | IDs required | confirmation showing ID, fund and amount |
| New idempotency key on retry | tool description | possible-duplicate warning |
| Says an action succeeded when it failed | structured error codes | client shows the raw result of changes |
| Wrong arithmetic in an answer | server computes totals | evaluation cases |
| Follows instructions hidden in a purpose text | text grants no permission | treat it as data in the prompt; human confirmation, since the model may still **request** an allowed action |

It cannot be eliminated. Keep people approving money, check what was asked against what was done, and run evaluations on every model or prompt change.

## 3. Testing

| Level | Today (planned) | Next |
|---|---|---|
| Unit | rules, parsing, validation | coverage report, mutation testing on money and state rules |
| Integration | real PostgreSQL, concurrency, roles | migration tests from the previous version, schema contract tests |
| Business scenarios | single workflows | month-end: exhaust a fund, many requests, reconcile |
| Load (after HTTP) | none | expected and peak users; target latency and error rate agreed first |
| Resilience | rollback | kill the server or database mid-approval, then reconcile |
| Security | role and tenant tests | dependency scanning, penetration test, prompt-injection suite |
| Model evaluation | none | right tool, right arguments, asks before changing, no invented data |
| Recovery | none | scheduled restore drill |
| UAT | none | below |

### UAT script (run by staff, on test data)

| # | Who | Task | Pass when |
|---|---|---|---|
| U1 | Case worker | Submit a rent request through the assistant | correct participant, fund and amount; status PENDING |
| U2 | Manager | Work the pending queue, approve one, reject one | balances match their expectation |
| U3 | Finance | Pay the approved request | paid once; summary agrees with their own total |
| U4 | Case worker | Try to approve | refused, with an understandable message |
| U5 | Manager | Explain a fund balance | can trace it to requests |

Sign-off: all pass, no wrong money movement, and the business owner accepts the open limitations.
