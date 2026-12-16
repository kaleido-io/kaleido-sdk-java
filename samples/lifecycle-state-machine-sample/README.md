# Lifecycle state machine sample

A workflow engine event processor that drives payment transactions with a state machine from the
[Subledger SDK](../../subledger-sdk/README.md#lifecycle-state-machines).

- [`PaymentMachine.java`](src/main/java/io/kaleido/subledger/sample/lifecycle/PaymentMachine.java)
  defines the machine. Its states are facts about the payment: `accepted`, then `settled` or
  `failed`. Entering `accepted` adds the `reserve` step; a completed `reserve` adds the `settle`
  step, and a completed `settle` makes the payment `settled`. A failed step makes it `failed`,
  through the machine's `onStepFailed` for any step. Entering a final state concludes the payment.
- [`PaymentLifecycleApp.java`](src/main/java/io/kaleido/subledger/sample/lifecycle/PaymentLifecycleApp.java)
  registers an event processor named `payments` and runs each batch through
  `StateMachines.handleEvents`.

```java
public static final StateMachine<Void> PAYMENT = StateMachine.define(machine -> machine
        .initial(go("accepted"))
        .states(states -> states
                .state("accepted", state -> state
                        .steps("reserve", "settle")
                        .then(go("settled")))
                .finalState("settled", COMPLETED)
                .finalState("failed", FAILED))
        .on(on -> on
                .stepFailed(StateMachine.ANY_STEP, Transition.to(List.of("failed"), (ctx, input) -> ...))));
```

The workflows that carry out `reserve` and `settle` are outside this sample: something else has
to pick each step up from its `step-added` event, do the work and write the step's outcome.

## Prerequisites

A Kaleido environment with:

- a **Workflow Engine** service;
- a **Subledger** service, with the transaction type whose payments the machine drives.

## Build

This is a standalone Gradle project, not part of the SDK build.

```bash
# Against the published SDK (needs a GitHub Packages PAT with read:packages)
GITHUB_ACTOR=<github-username> GITHUB_TOKEN=<pat> ./gradlew build

# Against the in-repo SDK checkout (this repo, for local development)
./gradlew -PsdkIncludeBuild=true build
```

The build runs the unit tests, which walk a payment through the machine without calling any
service.

## Run

```bash
cp config/config.sample.yaml config/config.yaml
# edit config/config.yaml: the Workflow Engine and Subledger URLs and credentials

export KALEIDO_CONFIG_FILE=config/config.yaml
./gradlew -PsdkIncludeBuild=true run
```

## Send it events

The processor does nothing until a stream delivers events to it. In the Workflow Engine, create a
stream of the transaction type's lifecycle events and set its event processor to handler
`payments` of provider `payment-lifecycle`. The stream should deliver a transaction's events in
order and one batch at a time, which the machine relies on.
