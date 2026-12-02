# Next Up: Final Build (Deliverable 5)

CS 2114, Fall 2026, Project 3: Designing for Change. Team: Vishnu, Luke, Jai, Gavin.

Next Up is a console office-hours line. Students `join` either the quick-question line or the regular line, anyone can see the `line`, and a student can `leave` with their name and the leave code they got when they joined. The TA enters TA mode with a PIN to `peek`, call the `next` student, remove a no-show by name, or `move` a "quick" question that turned out to be long into the regular line.

- MVP: join, line, TA mode, peek, next, quit.
- Change feature (D4): `leave`.
- Stretch goal (D5): the quick-question line, with alternating calls and the TA `move` command.

## Build and run

You need JDK 17+ and JUnit 5. The test suite has 137 tests (LinkedQueueTest 26, OfficeHoursTest 60, ConsoleViewTest 12, OfficeHoursControllerTest 39), and all of them pass.

### In Eclipse (the course setup)

Import the project with File → Import → Existing Projects into Workspace. The included `.classpath` sets `src/main/java` and `src/test/java` as source folders and adds JUnit 5.

- Run the program: right-click `src/main/java/nextup/controller/ProjectRunner.java` → Run As → Java Application, then type commands in the Console tab. The program opens with a short explanation and the command list. The TA PIN is 2114. Eclipse's console has no `System.console()`, so the PIN is echoed there.
- Run the tests: right-click `src/test/java` → Run As → JUnit Test.

### From a terminal (macOS, Linux, or Git Bash)

Program:

```
mkdir -p out
javac -d out $(find src/main -name '*.java')
java -cp out nextup.controller.ProjectRunner          # TA PIN defaults to 2114
java -cp out nextup.controller.ProjectRunner 9876     # or pass your own PIN
```

Tests, using the JUnit 5 console launcher jar (`junit-platform-console-standalone-1.10.2.jar` from Maven Central, saved in the project folder):

```
mkdir -p out
javac -d out -cp junit-platform-console-standalone-1.10.2.jar $(find src -name '*.java')
java -jar junit-platform-console-standalone-1.10.2.jar --class-path out --scan-classpath
```

The model tests (`LinkedQueueTest`, `OfficeHoursTest`) build `LinkedQueue` and `OfficeHours` directly. They use no view, no `Scanner`, and no `System.in`. Tests pass `Clock.fixed(...)` so join times are exact, and `CountingRandom` so leave codes come out 1111, 2222, 3333 in join order.

## How the code is organized

| Layer | Files |
|---|---|
| Model (`nextup.model`) | `LinkedQueue`, `Ticket`, `JoinReceipt`, `OfficeHours`, `EmptyQueueException`, `AlreadyInLineException` |
| View (`nextup.view`) | `OfficeHoursView` (interface), `ConsoleView` |
| Controller (`nextup.controller`) | `OfficeHoursController`, `ProjectRunner` |

Nothing in `nextup.model` imports the view or the controller. The view imports one model class, `Ticket`. Only the controller imports from both. Every command goes through `OfficeHoursController.handleCommand`, which calls the model and passes the result (or the caught exception's message) to one view method. `ConsoleView` has two fields, a `Scanner` and a `PrintStream`, and keeps no copy of the lines or the mode.

`OfficeHours` holds two `LinkedQueue<Ticket>` fields, `quickLine` and `regularLine`, and is the only class with a reference to either. Every rule lives there: input cleaning, duplicate names, the 50-student cap, TA permissions, leave codes, and the order the TA calls students in.

## Features

### MVP

| Command | Who | What it does |
|---|---|---|
| `join` | Anyone | Asks for a name, a topic, and whether it's a quick question. Prints your position in that line and your leave code. |
| `line` | Anyone | Shows both lines as numbered lists. |
| `ta` | TA | Asks for the PIN. The prompt changes to `[TA] >` while TA mode is on. |
| `peek` | TA | Shows who `next` would call, without removing them. |
| `next` | TA | Calls the next student. Quick questions are tagged `[quick question]`. |
| `student` | TA | Leaves TA mode. |
| `help` | Anyone | Lists the commands. TA commands only appear in TA mode. |
| `quit` | Anyone | Ends the session. |

### Change feature (D4): `leave`

A student can leave from anywhere in either line. The console can't tell who is typing, so each student proves the spot is theirs with the 4-digit leave code they got from `join`. A name that isn't in line is turned away before the code prompt.

```
> leave
Your name (or cancel): asdf
That name doesn't match anyone in line.
> leave
Your name (or cancel): Ben
Leave code (or cancel): 3159
Ben, you left the line.
```

In TA mode, `leave` asks only for a name and removes that student, which is how the TA clears a no-show.

The D4 version of student `leave` asked for nothing and removed whoever joined most recently at the keyboard. That broke as soon as a second student joined: with A, B, and C in line, B couldn't leave at all. D5 replaced it with the leave code. Details are under "Changes since D4" below.

### Stretch goal (D5): the quick-question line

`join` now asks `Quick question? (y/n, or cancel)`. Quick questions and regular questions wait in separate lines.

```
> line
Quick questions:
1. Ben (is the autograder down?)
Regular questions:
1. Ann (recursion bug)
2. Cy (linked list NPE)
```

- When both lines have students, the TA's calls alternate: quick, regular, quick, regular. When only one line has students, `next` calls from that one. A stream of quick questions can't starve the regular line, and a long regular line can't bury a quick question.
- `peek` always shows exactly who `next` will call.
- The duplicate-name check and the 50-student cap cover both lines together.
- `leave` and the TA's remove-by-name work in either line.
- `move` (TA only) sends a quick question that turned out to be long to the back of the regular line. The student keeps their topic, join time, and leave code.

```
[TA] > move
Name to move (or cancel): Ben
Moved Ben to the regular line, now #3.
```

The y/n answer is parsed in the controller, since typed answers only exist in the console (a GUI would use a checkbox). The alternation rule lives in the model, so any future view gets the same call order.

### Stretch goals status

- Done: leave the line (became the D4 change feature).
- Done: the quick-question line, with alternating calls and `move`.
- Not built: the wait-time estimate. We built the quick-question line instead.
- Not built: the GUI. The design still allows it: a GUI would replace `ConsoleView` and `OfficeHoursController` and leave the model alone.

## Bad input

Every bad-input case is handled without a crash, and each has at least one test.

| Bad input | Handled in | Test(s) |
|---|---|---|
| Blank name or topic | `OfficeHours.cleanName` / `cleanTopic` | `OfficeHoursTest.cleanNameRejectsBlankLongAndBadCharacters`, `cleanTopicRejectsBlankAndLong`; `OfficeHoursControllerTest.badNameAndTopicReprompt` |
| Typo'd command (`nxt`) | `handleCommand` | `OfficeHoursControllerTest.messyCommandsAndTypos` |
| Extra spaces or caps (`  NEXT `) | `handleCommand` | `OfficeHoursControllerTest.capsAndSpacesAroundNextStillWork`, `messyCommandsAndTypos` |
| `next` on an empty line | `OfficeHours.callNext` | `OfficeHoursTest.callNextEmptyAndStudentModeThrow`; `OfficeHoursControllerTest.nextOnEmptyLineDoesNotCrash` |
| Same student joins twice (`Vishnu` / `vishnu`), in either line | `OfficeHours.join` | `OfficeHoursTest.joinRejectsDuplicateWithExistingPosition`, `duplicateCheckSpansBothLinesAndReportsTheLineYouAreIn`; `OfficeHoursControllerTest.duplicateJoinShowsExistingPosition`, `duplicateAcrossLinesNamesTheLineYouAreIn` |
| Student types `next` or `peek` to skip ahead | `OfficeHours.callNext` / `peekNext` | `OfficeHoursTest.callNextEmptyAndStudentModeThrow`, `peekNextStudentModeAndEmptyThrow`; `OfficeHoursControllerTest.studentCannotSkipAhead` |
| 10,000-character name or topic | `cleanName` / `cleanTopic` | `OfficeHoursControllerTest.tenThousandCharacterNameAndTopicAreRejected` |
| Control characters in a name or topic | `cleanName` / `cleanTopic` | `OfficeHoursTest.cleanNameRejectsBlankLongAndBadCharacters`, `cleanTopicTrimsAndAllowsPunctuation` |
| Spam joins (51st student across both lines) | `OfficeHours.join` | `OfficeHoursTest.fullLineRejectsNewStudentButTellsExistingTheirSpot`, `fiftyCapCountsBothLinesTogether` |
| Wrong TA PIN | `OfficeHours.enterTaMode` | `OfficeHoursTest.enterTaModeChecksPin`; `OfficeHoursControllerTest.wrongPinStaysStudentAndPromptShowsTaTag` |
| `null` passed to `enqueue` or `remove` | `LinkedQueue` | `LinkedQueueTest.enqueueNullThrowsAndLeavesQueueUnchanged`, `removeNullThrowsAndLeavesQueueUnchanged` |
| End of input (Ctrl+D) at any prompt | `OfficeHoursController` | `OfficeHoursControllerTest.endOfInputIsQuit`, `endOfInputDuringStudentLeaveIsHandled`, `endOfInputDuringTaLeaveIsHandled`, `cancelOrEndOfInputAtQuickPromptJoinsNobody` |
| `leave` with someone else's leave code | `OfficeHours.leave` | `OfficeHoursTest.leaveWithSomeoneElsesCodeThrowsAndLineIsUnchanged`; `OfficeHoursControllerTest.studentLeaveWithSomeoneElsesCodeKeepsEveryoneInLine` |
| `leave` with a name nobody in line has | `OfficeHours.checkInLine` | `OfficeHoursTest.leaveWithANameNotInLineSaysSoBeforeLookingAtTheCode`, `checkInLineAcceptsAnyoneInLineAndRejectsEveryoneElse`; `OfficeHoursControllerTest.unknownNameIsTurnedAwayBeforeTheCodePrompt` |
| `leave` with a blank code or a badly formed name | `OfficeHours.leave` / `cleanName` | `OfficeHoursTest.leaveRejectsBlankCodesAndBadNames`; `OfficeHoursControllerTest.studentLeaveWithBlankCodeShowsMessage`, `studentLeaveRepromptsBadNamesThenAsksForTheCode` |
| `leave` after already leaving, being called, or being removed | `OfficeHours.leave` | `OfficeHoursTest.leaveTwiceThrowsTheSecondTimeAndLineIsUnchanged`, `leaveAfterBeingCalledThrows`, `leaveAfterTaRemovedYouThrows`; `OfficeHoursControllerTest.studentLeaveAfterBeingCalledShowsNoMatch` |
| Rejoining, then using the old leave code | `OfficeHours.join` hands out a new code | `OfficeHoursTest.rejoiningGetsANewCodeAndTheOldOneStopsWorking` |
| `cancel` at any `leave` prompt | `OfficeHoursController` | `OfficeHoursControllerTest.cancelAtEitherStudentLeavePromptKeepsYouInLine`, `cancelAtTaLeavePromptShowsRemoveMessageNotJoinMessage` |
| A student calls `removeStudent` | `OfficeHours.removeStudent` | `OfficeHoursTest.removeStudentInStudentModeThrowsAndLineIsUnchanged` |
| TA removes a name that isn't in line, or a bad name | `OfficeHours.removeStudent` | `OfficeHoursTest.removeStudentNotInLineThrowsAndLineIsUnchanged`, `removeStudentRejectsNullBlankLongAndBadCharacters`; `OfficeHoursControllerTest.taLeaveForANameNotInLineShowsMessageAndKeepsRunning`, `taLeaveRepromptsOnBadNamesThenWorks` |
| Anything other than y or n at the quick-question prompt | `OfficeHoursController.promptYesNo` | `OfficeHoursControllerTest.quickPromptAcceptsYesNoInAnyCaseAndRepromptsOnAnythingElse` |
| A student types `move` | Controller skips the prompt; `OfficeHours.moveToRegular` also refuses | `OfficeHoursTest.moveToRegularRejectsStudentModeRegularMissingAndBadNames`; `OfficeHoursControllerTest.studentCannotMoveAndIsNotAskedForAName` |
| TA moves someone already in the regular line, someone not in line, or a bad name | `OfficeHours.moveToRegular` | `OfficeHoursTest.moveToRegularRejectsStudentModeRegularMissingAndBadNames`; `OfficeHoursControllerTest.moveErrorsAreShownAndNothingChanges` |
| `remove` on an empty queue or of a missing entry | `LinkedQueue.remove` | `LinkedQueueTest.removeOnEmptyReturnsFalse`, `removeNotFoundReturnsFalseAndLeavesQueueUnchanged` |

## Changes since D4

| Class | What changed | Why |
|---|---|---|
| `Ticket` | New `leaveCode` (package-private getter) and `quick` fields, and a package-private `asRegular()` copy for `move` | The view gets `Ticket`s from the line display, so it must never be able to read a leave code. Tickets stay immutable, so moving one makes a copy. |
| `JoinReceipt` (new) | Holds the position, the leave code, and which line | `join` has to hand the code back exactly once, to the student who just joined. A plain `int` couldn't carry it. |
| `AlreadyInLineException` | Carries which line the existing spot is in | "You're already #1" is ambiguous with two lines. |
| `OfficeHours` | `lastJoined` removed. `leave(name, code)`, `checkInLine`, `moveToRegular`, and a second queue added. `getLine()` became `getQuickLine()` and `getRegularLine()`. A constructor that takes a `Random` was added for tests. | The `lastJoined` bug, then the stretch goal. |
| `OfficeHoursView` / `ConsoleView` | `showJoined`, `showAlreadyInLine`, and `showLine` gained a line parameter. New `showIntro()`. | Two lines to display, and the program now explains itself at startup. |
| `OfficeHoursController` | Leave-code prompt, name check before the code, quick-question prompt, `move` command, intro and help at startup | Console-side input for the new features. |
| `LinkedQueue`, `EmptyQueueException`, `ProjectRunner` | Unchanged | Two `LinkedQueue`s needed no new queue operations. |

What the D4 bug showed: the D4 design put "who is typing" in a single model field. A one-slot memory can't represent a line of people, and the old tests only ever had the most recent joiner leave, so they never caught it. The leave code moves identity onto each ticket, where it belongs.

## Known limits

- Leave codes are 4 digits, so someone could guess another student's code. That's unlikely at a shared console, and there are no logins to do better.
- Everyone can see every name in line. That's by design: the line display is public.
- The default demo PIN (2114) matches the course number. For real use, pass a different PIN to `ProjectRunner`.
- PIN and leave-code masking only works in a real terminal. Eclipse's console echoes them.
- Names allow only letters, spaces, hyphens, and apostrophes, so "Jean-Luc 2nd" is rejected.
- `ProjectRunner` and the `System.console()` path have no tests. `ProjectRunner` has no logic, and we ran it by hand with piped input.

## The 3-minute demo

Leave codes are random, so the person at the keyboard reads each code off the screen when it's needed.

| Time | What we show | Commands |
|---|---|---|
| 0:00 to 0:15 | Start `ProjectRunner`. The intro and command list print on their own. | |
| 0:15 to 0:55 | Ann (regular), Ben (quick, typing `maybe` first to show the y/n re-prompt), Cy (regular), Dee (quick). Bad input on the way: a blank name, `Ann123`, and a duplicate `ann` that answers "You're already #1 in the regular line." | `join` ×5 |
| 0:55 to 1:05 | Show both lines | `line` |
| 1:05 to 1:35 | Change feature: `leave` as `asdf` is turned away, Cy tries the wrong code, then leaves with the right one | `leave` ×3, `line` |
| 1:35 to 1:45 | A student tries to skip ahead | `next` |
| 1:45 to 2:25 | TA: wrong PIN, right PIN, `peek` shows Ben `[quick question]`, `move` Dee to the regular line, then `next` ×3 calls Ben, Ann, Dee (alternating while both lines have students) | `ta`, `ta`, `peek`, `move`, `next` ×3 |
| 2:25 to 2:35 | `next` on the empty line, then quit | `next`, `quit` |
| 2:35 to 2:50 | Run `src/test/java` in Eclipse and show 137 green tests | |
| 2:50 to 3:00 | Buffer | |

## Attribution

Owners come from the Division of Work in our specification and the D3 Next Steps. Every member has substantive work on at least one class and one test file.

| File | Who | How |
|---|---|---|
| `LinkedQueue.java` | Luke | D3: GenAI-assisted first draft, Luke reviewed/revised. D4: `remove` GenAI-assisted, Luke reviewed and tested the four unlink cases. Unchanged in D5. |
| `EmptyQueueException.java` | Luke | GenAI-assisted; Luke reviewed/revised. Unchanged since D3. |
| `AlreadyInLineException.java` | Vishnu | GenAI-assisted; Vishnu reviewed/revised. D5: line flag GenAI-assisted (Claude), Vishnu reviewed. |
| `Ticket.java` | Vishnu | GenAI-assisted; Vishnu reviewed/revised. D5: leave code, quick flag, and `asRegular` GenAI-assisted (Claude), Vishnu reviewed. |
| `JoinReceipt.java` | Vishnu | New in D5. GenAI-assisted (Claude), Vishnu reviewed. |
| `OfficeHours.java` | Vishnu | D3: GenAI-assisted first draft, Vishnu reviewed/revised. D4: `leave`, `removeStudent`, and `lastJoined` GenAI-assisted; Vishnu chose the student/TA split, reviewed, and tested. D5: found the `lastJoined` bug, chose the leave-code fix and the quick-question design (join prompt, 1:1 alternation, two lists, TA move); code GenAI-assisted (Claude), Vishnu reviewed and tested. |
| `OfficeHoursView.java` | Jai, Vishnu | GenAI-assisted; Jai reviewed/revised. D5: line parameters and `showIntro` GenAI-assisted (Claude), Vishnu reviewed. |
| `ConsoleView.java` | Jai, Vishnu | GenAI-assisted; Jai reviewed/revised. D4: two `leave` help lines, Jai reviewed. D5: two-list display, quick tag, help lines, and intro text GenAI-assisted (Claude); Vishnu picked the intro wording and reviewed. |
| `OfficeHoursController.java` | Gavin, Vishnu | GenAI-assisted; Gavin, Vishnu reviewed/revised. D4: `leave` case, `doLeave`, `doRemove`, and the `cancelMessage` parameter GenAI-assisted, Gavin reviewed/tested. D5: leave-code prompt, name-first check, `promptYesNo`, `doMove`, and startup help GenAI-assisted (Claude), Vishnu reviewed. |
| `ProjectRunner.java` | Gavin | GenAI-assisted; Gavin reviewed/revised. Unchanged since D3. |
| `LinkedQueueTest.java` | Luke | GenAI-assisted from the spec's test plan; Luke reviewed/revised. D4: `remove` and interleaved-order tests GenAI-assisted, Luke reviewed. Unchanged in D5. |
| `OfficeHoursTest.java` | Vishnu | GenAI-assisted from the spec's test plan; Vishnu reviewed/revised. D4: 18 `leave` and `removeStudent` tests GenAI-assisted, Vishnu reviewed. D5: leave-code and quick-line tests (60 total) GenAI-assisted (Claude), Vishnu reviewed. |
| `ConsoleViewTest.java` | Jai, Vishnu | GenAI-assisted; Jai reviewed/revised. D4: two help/line tests GenAI-assisted, Jai reviewed. D5: two-list, quick tag, and intro tests GenAI-assisted (Claude), Vishnu reviewed. |
| `OfficeHoursControllerTest.java` | Gavin, Vishnu | GenAI-assisted; Gavin, Vishnu reviewed/revised. D4: ten `leave` tests GenAI-assisted, Gavin reviewed. D5: leave-code, quick-line, `move`, and startup tests GenAI-assisted (Claude), Vishnu reviewed. |
| `CountingRandom.java` (test helper) | Vishnu | New in D5. GenAI-assisted (Claude), Vishnu reviewed. |
| `README.md` | All | GenAI-assisted draft; team reviewed/revised. D5 rewrite drafted by Claude from the code, Vishnu reviewed. |

### GenAI note (since D4)

We used Claude for all of the D5 code changes. It worked directly in our project folder, so it read the actual code instead of a description of it.

1. Bug fix. Vishnu reported the bug in his own words: "students are unable to leave the current queue if someone else joins after them (eg you have students A, B and C join. B is unable to leave without a TA removing them unless C leaves)." Claude read `OfficeHours` and traced it to `lastJoined`, a single field standing in for "whoever is typing." It proposed asking for a name and pointed out the cost: any student could then remove anyone, the exact problem we split `leave` over in D4. It suggested a per-student leave code as the fix for that, and Vishnu chose the leave code.
2. Follow-up. After trying it, Vishnu asked for an unknown name to be turned away before the code prompt. Claude added `checkInLine` to the model so the rule stays in one place.
3. Rubric check. We gave Claude the D5 instructions and rubric and asked whether the code met them. It found that we had no stretch goal beyond the D4 feature, plus a stale README.
4. Stretch goal. We asked for the quick-question line and told Claude to ask clarifying questions first. It asked how students pick the line, what order the TA calls in, how to display the two lines, and which extras to add. Vishnu chose the join prompt, 1:1 alternation, two labeled lists, and the TA `move` command. Claude made the smaller calls (quick first when both lines have students, `move` only goes quick to regular) and listed them for review.
5. Startup intro. Claude drafted two versions of the intro text and Vishnu picked the short one.

Claude wrote the tests for each change (the suite went from 97 to 137). It couldn't download JUnit in its environment, so it ran the suite with a small stand-in runner. To check that the alternation tests actually test something, it broke the alternation rule on purpose, and 3 tests failed as they should. We then ran all 137 under JUnit 5 in Eclipse. Claude also ran `ProjectRunner` with piped input through joins in both lines, a duplicate, a bad y/n answer, the line display, TA mode, `move`, and `next`, and it drafted this README from the final code.

What went well: because Claude read the real code, it found the root cause on the first pass, and asking it to question us before building kept the design decisions ours. What went poorly: it can't run a real terminal, so PIN and leave-code masking still have to be checked by hand, and its first test run used a stand-in for JUnit until we ran the suite in Eclipse.
