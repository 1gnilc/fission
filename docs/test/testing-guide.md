# Server Test Evidence Guide

Use this guide to choose and evaluate Server tests. The repository-level Test Evidence Gate in [`AGENTS.md`](../../AGENTS.md) is authoritative for test value. [`test-strategy.md`](test-strategy.md) is the single source of truth for test suffixes, Maven lanes, source locations, Testcontainers infrastructure, and cleanup.

## 1. Applying the Repository Gate

Apply the repository Test Evidence Gate before choosing a Server test layer. The root instruction owns the gate; this guide only routes accepted evidence to Server seams and explains the Server red-proof workflow.

Locate the component that owns the contract, then search for an existing authoritative test at that boundary. If the gate identifies a distinct evidence need, use the narrowest seam below that can exercise the owner rather than creating tests for every touched layer.

## 2. Server Mock Interpretation

At a Service or domain seam, Mappers, Payment Providers, clocks, and message publishers may be collaborators. Their test doubles provide external facts or failures; the real Service or domain subject owns the business decision under assertion.

At a Controller seam, the Controller and its exception mapping are the subject. A mocked Service supplies an upstream result or failure, so assertions are limited to request binding, delegation, and response mapping.

At Mapper and cache seams, the storage behavior itself is the subject. Exercise it through the real infrastructure selected by [`test-strategy.md`](test-strategy.md) rather than replacing that behavior with a mock.

### Invalid business-input example

This does not prove that missing Real Customer Classification is rejected:

```java
doThrow(new InvalidArgumentException("Classification is required."))
        .when(customerService).updateRealCustomer(any());
```

The mock created the business conclusion, so the request data did not cause the error. The same setup is valid only when the test is explicitly limited to transport behavior, for example `serviceInvalidArgumentUsesTheBusinessErrorEnvelope`.

To prove the business rule, call the real Service subject with the invalid command and assert its real exception. Peripheral dependencies may remain mocked; they must not manufacture the exception being asserted.

### Collaborator-fact example

This boundary is valid when the real Service owns duplicate detection:

```java
when(userMapper.selectCount(any())).thenReturn(1L);

assertThatThrownBy(() -> users.create(command))
        .isInstanceOf(DuplicateEmailException.class);

verify(userMapper, never()).insert(any());
```

The Mapper mock supplies only the existing-row fact. The real Service classifies that fact as a duplicate and prevents insertion.

## 3. Evidence Route

Choose a layer only after the repository gate identifies distinct evidence. [`test-strategy.md`](test-strategy.md) maps each selected seam to its test suffix and Maven lane.

| Contract to prove | Preferred authoritative seam | Allowed mock boundary |
| --- | --- | --- |
| Pure business validation, calculation, state transition, or failure ordering | Real Service or domain subject | Mapper, Provider, clock, message publisher, and other peripheral collaborators |
| Route, request binding, JSON shape, HTTP status, content type, business code, or exception envelope | Controller and exception-advice boundary | Service may be mocked; the evidence remains transport-only |
| Mapper SQL, indexes, constraints, pagination, or logical deletion | Mapper against the real database | Boundaries unrelated to the database behavior being claimed |
| Cache value, TTL, atomic operation, Pub/Sub, or lock semantics | Cache adapter against the real cache | Boundaries unrelated to the cache behavior being claimed |
| Spring transaction, event, AOP, or collaboration among real components | Focused application context | Boundaries outside the collaboration being tested |
| Critical public HTTP flow, authorization, thread boundary, or persisted outcome | Running application at its network boundary | External Providers may use protocol-equivalent boundaries; keep the business chain real |

Assert HTTP status and `R.code` separately because they are different contracts.

### Controller mock exceptions are Transport Evidence

When a mocked Service throws in a Controller test, the test may prove only that:

- the Controller invokes the intended business entry point;
- the Controller or exception advice maps the failure to the intended HTTP status, content type, `R.code`, and JSON envelope;
- Controller-owned binding or response conversion is correct.

It must not be named or reported as proof that an invalid business input was rejected or that Service validation ran. A Service-owned negative rule needs one of these authoritative tests:

- a focused test using the real Service subject; or
- an integration/API test that traverses the real Service.

Do not require both by default. Keep both only when the focused test adds branch coverage or diagnosis and the higher test adds cross-layer evidence.

Test a shared exception envelope once at its authoritative advice or transport owner. Do not repeat the same mocked exception in every Controller. If one test covers malformed JSON and a mocked business exception, separate the two contracts in its structure and assertions.

## 4. Bug-Fix Red Proof

The repository gate requires a bug-fix test to distinguish the broken rule from the candidate under the same focused command. Use the following Server workflow to produce that record.

### Buggy-State Replay

Prefer replay when the test can run against the pre-fix state:

1. Create a temporary worktree at the buggy commit.
2. Apply only the test change needed to express the contract.
3. Run the smallest relevant test command.
4. Confirm the test fails because of the reported behavior, not compilation, fixtures, or environment setup.
5. Run the same command against the candidate fix and confirm it passes.

### Targeted Mutation

Use one targeted mutation when the feature did not exist in the old state, the new test cannot apply there, or that state cannot compile. Remove or reverse only the repaired guard, branch, mapping, or state transition that owns the contract.

Run the test against the mutant, restore the candidate, and run the same command again. Perform the mutation in a temporary worktree when practical, and remove all mutant and diagnostic artifacts before delivery.

Record:

- the buggy commit or exact mutation;
- the focused command;
- the failing test and failure summary;
- the passing result from the candidate under the same command.

| Buggy or mutant | Candidate | Meaning |
| --- | --- | --- |
| FAIL | PASS | The test distinguishes the repaired defect |
| PASS | PASS | The test is existing regression evidence, not proof of this repair |
| FAIL | FAIL | The test, environment, or fix still has a problem |
| PASS | FAIL | The test direction or candidate behavior may be wrong |

Documentation, formatting, pure renames, and tests not claimed as bug-fix evidence do not require Red Proof. New tests remain subject to the repository gate.

If no correct seam can reach the real defect, record the limitation. Do not replace the missing evidence with a shallower mock that is programmed to return the expected failure.

## 5. Working Loop and Completion

1. State the current contract and the regression it must catch.
2. Search for an existing authoritative test before adding another.
3. Select the lightest sufficient seam from the evidence route.
4. For a bug fix, establish Red Proof before treating the test as repair evidence.
5. Run the smallest focused command while editing.
6. Run the owning lane required by the affected seam before delivery.
7. Record the authoritative test, command, and result in the PR or delivery notes.

Use [`test-strategy.md`](test-strategy.md) for the exact Maven lanes, naming, package locality, infrastructure, transaction behavior, guarded cleanup, and random-port lifecycle.

The work is complete when the selected seam has passed its required focused and owning-lane commands and the delivery record identifies the authoritative test. For a bug fix, that record also includes the failing broken state and passing candidate.

For documentation-only changes that do not alter application or test behavior, verify document scope, links, and formatting instead of running application test suites.
