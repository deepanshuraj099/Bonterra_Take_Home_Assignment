# Out of Scope: How It Would Be Built in Practice

**Supplementary reading. None of this is implemented, and it is not part of the page-limited submission.** Each item was excluded by the assignment. These are design sketches to discuss, not verified designs.

## 1. Frontend

**In practice:** a web app for the three roles: a case worker form, a manager approval queue, a finance payment queue and a fund dashboard. It calls a REST API that uses the **same application services** as the MCP tools, so rules are not written twice.
**Build:** add REST controllers beside the `mcp` package; React or Angular; server-side pagination and search; show the request history.
**Prerequisites:** real sign-in (item 3), agreed screens with staff, accessibility requirements (WCAG 2.1 AA), hosting (item 4).

## 2. Real banking or payment-provider integration

**In practice:** finance does not just mark a request paid; money is sent to a payee (often a landlord or utility, not the participant) through a bank file or a payment provider.
**Build:** add a `payee` and a `payment` table with states `INITIATED → SUBMITTED → SETTLED | FAILED | RETURNED`. Write an outbox row in the approval or payment transaction; a worker sends it with an idempotency key. Receive signed webhooks, apply each once, and reconcile daily against the bank statement. The request becomes PAID only on settlement.
**Prerequisites:** provider contract and sandbox, organisation verification with the provider, secure storage of payee details (prefer provider tokens over account numbers), two-person authorisation above a limit, an accounting and audit sign-off.

## 3. OAuth and production identity

**In practice:** staff sign in with the organisation's identity provider; the MCP server is an OAuth 2.1 resource server over Streamable HTTP. Token checks and mapping are in [architecture.md](../architecture.md), section 6.
**Build:** `spring-boot-starter-oauth2-resource-server`; a membership table keyed by issuer and subject; protected-resource metadata; per-request security context; a way to disable a user at once.
**Prerequisites:** an authorization provider that supports MCP clients' registration and resource indicators, HTTPS and a public URL, a joiner/leaver process, a security review.

## 4. Remote hosting and cloud deployment

**In practice:** the jar runs as a container behind a load balancer, with a managed PostgreSQL.
**Build:** switch to the Streamable HTTP transport; Dockerfile; infrastructure as code; secrets manager; Flyway as a separate deploy step; health checks, structured logs, metrics and alerts; automated backups with a tested restore. The `setup` reset command must be impossible to run in production.
**Prerequisites:** item 3 first (never expose this without authentication), a cloud account and budget, data-residency decision, an upgrade to a supported Spring Boot line.

## 5. Custom AI agent or hosted model integration

**In practice:** staff chat with an assistant that calls these tools. The server stays model-neutral.
**Build:** start with an existing MCP client instead of a custom agent. A custom one needs a tool loop, a system prompt, confirmation before every change, conversation logging and an evaluation set.
**Prerequisites:** provider agreement covering participant data (retention, training use, region), a budget per conversation, evaluation data, a human approval step. See [TODO.md](TODO.md), Technical.

## 6. MCP resources and prompts

**In practice:** *resources* expose read-only context a client can attach, such as `funds://summary` or `request://{id}`; *prompts* are reusable templates such as "review the pending queue".
**Build:** register them like tools, with the **same identity, role and tenant checks**, since a resource is another way to read data.
**Prerequisites:** a client that uses them, and a real need that tools do not already meet.

## 7. Participant intake

**In practice:** register a person, check eligibility, record consent and documents, and detect an existing record.
**Build:** intake tool or form; duplicate matching on several attributes (never name alone) with a human decision to merge; consent records; encrypted document storage.
**Prerequisites:** eligibility rules from the business, privacy notice and lawful basis, retention and deletion policy, decision on which data is sensitive.

## 8. Grant applications

**In practice:** the money in a fund comes from a grant with a period, allowed expense types and reporting duties.
**Build:** `grant` with dates and restrictions, funds created from awards, allocation changes recorded as ledger entries, approval checks against period and category, funder reports from the ledger.
**Prerequisites:** funder rules, accounting treatment, owners for the reporting calendar.

## 9. Partial payments

**In practice:** rent may be paid in instalments, or the invoice is lower than approved.
**Build:** one payment row per instalment with its own idempotency key; status `PARTIALLY_PAID`; guarded update so the sum never exceeds the approved amount; drop the one-PAYMENT-per-request ledger unique key in favour of one per payment; a way to release the unused remainder (item 10).
**Prerequisites:** rule for closing a part-paid request and who may do it.

## 10. Cancellations

**In practice:** an approved request may no longer be needed. Today its money stays committed for ever, which is the most important gap for real use.
**Build:** `APPROVED → CANCELLED`; guarded `committed -= amount`; ledger entry `RELEASE`; reason and actor required; reconciliation becomes committed = reservations − payments − releases.
**Prerequisites:** who may cancel, whether a second approval is needed, time limits.

## 11. Refunds

**In practice:** a landlord returns money, or a payment was wrong.
**Build:** never edit the original payment. Add a `REFUND` ledger entry linked to it, with `paid -= amount`, capped at the amount paid; update the reconciliation formula.
**Prerequisites:** whether refunded money returns to the fund (the grant may forbid it), accounting treatment, evidence required.

## 12. External payment failures

**In practice:** the provider rejects, times out or returns a payment days later.
**Build:** the payment states of item 2; on a timeout **query the provider before retrying**, reusing the same idempotency key; keep money committed while the outcome is unknown; queue failures for a person; alert on stuck payments.
**Prerequisites:** the provider's failure codes and retry guarantees, an operations owner.

## 13. Multiple currencies

**In practice:** funds and payments in more than USD.
**Build:** a currency on each fund, amounts stored with their currency and minor-unit precision, no arithmetic across currencies without a recorded rate and rate date.
**Prerequisites:** a real business need, a rate source, accounting rules for exchange differences.
