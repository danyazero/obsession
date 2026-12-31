package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class JsServerHandlerTest {

    private static final Position AT = Position.NONE;
    private static final VariableExpression DRAFT = variable("draft", VariableKind.STATE);
    private static final VariableExpression STATS = variable("stats", VariableKind.STATE);
    private static final VariableExpression TASKS = variable("tasks", VariableKind.STATE);
    private static final VariableExpression TITLE = variable("title", VariableKind.LOCAL);
    private static final VariableExpression SAVED = variable("saved", VariableKind.LOCAL);

    private static final Map<String, String> HASHES = Map.of("app.Notes", "k3f9a");

    private final JsExpressions expressions = new JsExpressions(new Imports(RuntimeFixture.MANIFEST, List.of()));

    @Test
    void joinedRuns_areOneCall_andEachRunTakesItsResultInTheOrderOfTheSource_andALocalThatARunWritesIsDeclared() {
        var handler = handler(
                new LocalDeclaration(TITLE, DRAFT, AT),
                assign(DRAFT, literal("")),
                run("add", 0, 0, List.of(argument("title", TITLE)), List.of(new RunWrite("saved", SAVED)), false),
                new TryStatement(
                        block(run("add.2", 0, 1, List.of(), List.of(), false)),
                        List.of(new CatchClause(List.of("app.LimitException"), variable("e", VariableKind.LOCAL), block(assign(DRAFT, TITLE)), AT)),
                        null, AT),
                run("add.3", 0, 2, List.of(argument("saved", SAVED), argument("title", TITLE)), List.of(new RunWrite("stats", STATS)), false));

        assertEquals("""
                onClick: async () => {
                  let title$, saved$, r$0;
                  startBatch();
                  try {
                    title$ = $draft();
                    $draft("");
                  } finally {
                    endBatch();
                  }
                  r$0 = await call(null, "k3f9a", [
                    { action: "add", args: () => ({ title: title$ }), writes: ["saved"] },
                    { action: "add.2", args: () => ({}) },
                    { action: "add.3", args: () => ({ saved: saved$, title: title$ }), writes: ["stats"] }
                  ]);
                  const v$0_0 = await run(r$0, 0);
                  saved$ = v$0_0.set.saved;
                  try {
                    await run(r$0, 1);
                  } catch (e$) {
                    if (!caught(e$, ["app.LimitException"])) throw e$;
                    startBatch();
                    try {
                      $draft(title$);
                    } finally {
                      endBatch();
                    }
                  }
                  const v$0_2 = await run(r$0, 2);
                  startBatch();
                  try {
                    $stats(v$0_2.set.stats);
                  } finally {
                    endBatch();
                  }
                },
                """, print(handler));
    }

    @Test
    void value_isTakenBeforeItsStatement() {
        var create = run("add", 0, 0, List.of(argument("title", DRAFT)), List.of(), true);
        var handler = handler(new ListAdd(TASKS, create, ListEnd.LAST, AT), assign(DRAFT, literal("")));

        assertEquals("""
                onClick: async () => {
                  let r$0;
                  r$0 = await call(null, "k3f9a", [
                    { action: "add", args: () => ({ title: $draft() }) }
                  ]);
                  const v$0_0 = await run(r$0, 0);
                  startBatch();
                  try {
                    $tasks.add(v$0_0.value);
                    $draft("");
                  } finally {
                    endBatch();
                  }
                },
                """, print(handler));
    }

    @Test
    void valueThatIsReadAsAList_isTakenBeforeItsStatement() {
        var find = run("find", 0, 0, List.of(), List.of(), true);
        var handler = handler(assign(STATS, new ListSnapshot(find, AT)));

        assertEquals("""
                onClick: async () => {
                  let r$0;
                  r$0 = await call(null, "k3f9a", [
                    { action: "find", args: () => ({}) }
                  ]);
                  const v$0_0 = await run(r$0, 0);
                  startBatch();
                  try {
                    $stats(v$0_0.value);
                  } finally {
                    endBatch();
                  }
                },
                """, print(handler));
    }

    @Test
    void conditionThatJoinsTheRunBefore_takesItsResultFromTheSameCall() {
        var handler = handler(
                run("save", 0, 0, List.of(), List.of(), false),
                new IfStatement(run("exists", 0, 1, List.of(), List.of(), true), block(assign(DRAFT, literal(""))), null, AT));

        assertEquals("""
                onClick: async () => {
                  let r$0;
                  r$0 = await call(null, "k3f9a", [
                    { action: "save", args: () => ({}) },
                    { action: "exists", args: () => ({}) }
                  ]);
                  await run(r$0, 0);
                  const v$0_1 = await run(r$0, 1);
                  if (v$0_1.value) {
                    startBatch();
                    try {
                      $draft("");
                    } finally {
                      endBatch();
                    }
                  }
                },
                """, print(handler));
    }

    @Test
    void conditionOfAnIf_isTakenBeforeTheIf_alsoInAnElseIf() {
        var exists = run("save", 0, 0, List.of(argument("draft", DRAFT)), List.of(), true);
        var full = run("save.2", 1, 0, List.of(), List.of(), true);
        var handler = handler(new IfStatement(exists,
                block(assign(DRAFT, literal("taken"))),
                new IfStatement(full, block(assign(DRAFT, literal("full"))), block(assign(DRAFT, literal(""))), AT),
                AT));

        assertEquals("""
                onClick: async () => {
                  let r$0, r$1;
                  r$0 = await call(null, "k3f9a", [
                    { action: "save", args: () => ({ draft: $draft() }) }
                  ]);
                  const v$0_0 = await run(r$0, 0);
                  if (v$0_0.value) {
                    startBatch();
                    try {
                      $draft("taken");
                    } finally {
                      endBatch();
                    }
                  } else {
                    r$1 = await call(null, "k3f9a", [
                      { action: "save.2", args: () => ({}) }
                    ]);
                    const v$1_0 = await run(r$1, 0);
                    if (v$1_0.value) {
                      startBatch();
                      try {
                        $draft("full");
                      } finally {
                        endBatch();
                      }
                    } else {
                      startBatch();
                      try {
                        $draft("");
                      } finally {
                        endBatch();
                      }
                    }
                  }
                },
                """, print(handler));
    }

    @Test
    void runInAFinallyBlock_isARunOfItsOwnRequest() {
        var handler = handler(new TryStatement(
                block(run("close", 0, 0, List.of(), List.of(), false)),
                List.of(),
                block(run("close.2", 1, 0, List.of(), List.of(new RunWrite("stats", STATS)), false)),
                AT));

        assertEquals("""
                onClick: async () => {
                  let r$0, r$1;
                  try {
                    r$0 = await call(null, "k3f9a", [
                      { action: "close", args: () => ({}) }
                    ]);
                    await run(r$0, 0);
                  } finally {
                    r$1 = await call(null, "k3f9a", [
                      { action: "close.2", args: () => ({}), writes: ["stats"] }
                    ]);
                    const v$1_0 = await run(r$1, 0);
                    startBatch();
                    try {
                      $stats(v$1_0.set.stats);
                    } finally {
                      endBatch();
                    }
                  }
                },
                """, print(handler));
    }

    @Test
    void runThatWritesABoundField_writesTheSignalOfTheOwner_inABatch() {
        var value = variable("value", VariableKind.BOUND);
        var handler = handler(run("load", 0, 0, List.of(), List.of(new RunWrite("value", value)), false));

        assertEquals("""
                onClick: async () => {
                  let r$0;
                  r$0 = await call(null, "k3f9a", [
                    { action: "load", args: () => ({}), writes: ["value"] }
                  ]);
                  const v$0_0 = await run(r$0, 0);
                  startBatch();
                  try {
                    p.value(v$0_0.set.value);
                  } finally {
                    endBatch();
                  }
                },
                """, print(handler));
    }

    @Test
    void helperWithARun_isAnAsynchronousFunction_withItsOwnLocalsAndBatches() {
        var name = variable("name", VariableKind.LOCAL);
        var helper = new HandlerExpression(null, List.of(name), block(
                new LocalDeclaration(SAVED, null, AT),
                run("add", 0, 0, List.of(argument("name", name)), List.of(new RunWrite("saved", SAVED)), false),
                new ListAdd(TASKS, SAVED, ListEnd.LAST, AT)), AT);
        var handler = handler(assign(DRAFT, literal("")), new CallbackCall(helper, List.of(TITLE), AT));

        assertEquals("""
                onClick: async () => {
                  let r$0;
                  startBatch();
                  try {
                    $draft("");
                  } finally {
                    endBatch();
                  }
                  await (async (name$) => {
                    let saved$;
                    r$0 = await call(null, "k3f9a", [
                      { action: "add", args: () => ({ name: name$ }), writes: ["saved"] }
                    ]);
                    const v$0_0 = await run(r$0, 0);
                    saved$ = v$0_0.set.saved;
                    startBatch();
                    try {
                      $tasks.add(saved$);
                    } finally {
                      endBatch();
                    }
                  })(title$);
                },
                """, print(handler));
    }

    @Test
    void valueOfAHelperWithARun_isTakenBeforeItsStatement() {
        var helper = new HandlerExpression(null, List.of(), block(
                new ReturnStatement(run("create", 0, 0, List.of(), List.of(), true), AT)), AT);
        var handler = handler(new ListAdd(TASKS, new CallbackCall(helper, List.of(), AT), ListEnd.LAST, AT));

        assertEquals("""
                onClick: async () => {
                  let r$0;
                  const h$0_0 = await (async () => {
                    r$0 = await call(null, "k3f9a", [
                      { action: "create", args: () => ({}) }
                    ]);
                    const v$0_0 = await run(r$0, 0);
                    startBatch();
                    try {
                      return v$0_0.value;
                    } finally {
                      endBatch();
                    }
                  })();
                  startBatch();
                  try {
                    $tasks.add(h$0_0);
                  } finally {
                    endBatch();
                  }
                },
                """, print(handler));
    }

    @Test
    void request_hasEachPositionOnce_andOneOwner_inTheClosure() {
        var gap = handler(run("add", 0, 0, List.of(), List.of(), false), run("add.2", 0, 2, List.of(), List.of(), false));
        var owners = handler(run("add", 0, 0, List.of(), List.of(), false),
                new ServerRun("app.Other", "add", 0, 1, List.of(), List.of(), false, AT));
        var unknown = handler(new ServerRun("app.Other", "add", 0, 0, List.of(), List.of(), false, AT));

        assertThrows(IllegalArgumentException.class, () -> print(gap));
        assertThrows(IllegalArgumentException.class, () -> print(owners));
        assertThrows(IllegalArgumentException.class, () -> print(unknown));
    }

    private String print(HandlerExpression handler) {
        var js = new JsWriter();
        var calls = new ServerCalls(HASHES, ServerRuns.in(handler.body()));
        new JsServerHandler(expressions, calls, JsServerHandler.status(handler)).print(js, "onClick: ", handler, ",");

        return js.finish();
    }

    @Test
    void helperCalledTwice_isOneRequestThatEachCallSendsAgain() {
        var helper = new HandlerExpression(null, List.of(), block(run("create", 412, 0, List.of(), List.of(), false)), AT);
        var handler = handler(new CallbackCall(helper, List.of(), AT), new CallbackCall(helper, List.of(), AT));

        assertEquals("""
                onClick: async () => {
                  let r$412;
                  await (async () => {
                    r$412 = await call(null, "k3f9a", [
                      { action: "create", args: () => ({}) }
                    ]);
                    await run(r$412, 0);
                  })();
                  await (async () => {
                    r$412 = await call(null, "k3f9a", [
                      { action: "create", args: () => ({}) }
                    ]);
                    await run(r$412, 0);
                  })();
                },
                """, print(handler));
    }

    private static HandlerExpression handler(Expression... statements) {
        return new HandlerExpression(null, List.of(), block(statements), AT);
    }

    private static ServerRun run(String action, int request, int index, List<RunArgument> arguments, List<RunWrite> writes, boolean value) {
        return new ServerRun("app.Notes", action, request, index, arguments, writes, value, AT);
    }

    private static RunArgument argument(String key, Expression value) {
        return new RunArgument(key, value);
    }

    private static BlockExpression block(Expression... statements) {
        return new BlockExpression(List.of(statements), AT);
    }

    private static AssignmentExpression assign(Expression over, Expression value) {
        return new AssignmentExpression(over, value, AT);
    }

    private static VariableExpression variable(String name, VariableKind kind) {
        return new VariableExpression(name, kind, AT);
    }

    private static LiteralExpression literal(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, AT);
    }
}
