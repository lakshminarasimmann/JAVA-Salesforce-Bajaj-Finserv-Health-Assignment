# Quiz Leaderboard System — Complete Explanation

---

## Part 1: The Problem

### What is this about?

This project simulates a real-world backend integration problem. It represents a **quiz show** where multiple participants (Alice, Bob, Charlie) receive scores across several **rounds** (R1, R2, R3...). The objective is to compute a **leaderboard** — ranking participants by their total scores.

### Where does the data come from?

The data is not available locally. It lives on a remote **Validator API** (a server hosted by Bajaj/Vidal). The application must **fetch** the data by calling the server's API.

The catch is that all the data cannot be retrieved in a single call. The server provides it in **10 chunks** called **polls** (numbered 0 through 9). Think of it like reading a book across 10 pages.

### What's the tricky part? — DUPLICATES

This is the core challenge. In real-world distributed systems, the **same data can be delivered more than once**. The server deliberately does this to test correctness.

Here's a concrete example:

```
Poll 0 returns:
  → Alice scored 10 in Round R1
  → Bob scored 20 in Round R1

Poll 3 returns:
  → Alice scored 10 in Round R1    ← DUPLICATE! Same event as Poll 0
  → Charlie scored 30 in Round R2  ← NEW event

Poll 7 returns:
  → Alice scored 10 in Round R1    ← DUPLICATE again!
```

**If duplicates are naively added up:**
- Alice = 10 + 10 + 10 = **30** ❌ WRONG

**If duplicates are correctly ignored:**
- Alice = 10 (counted only once) = **10** ✅ CORRECT

### How are duplicates identified?

Two events are considered the **same** if they share the same `roundId` AND `participant`. For example:
- `{roundId: "R1", participant: "Alice", score: 10}` in Poll 0
- `{roundId: "R1", participant: "Alice", score: 10}` in Poll 3

These are the **same event** (same round, same person) → counted only once.

But:
- `{roundId: "R1", participant: "Alice", score: 10}` 
- `{roundId: "R2", participant: "Alice", score: 50}`

These are **different events** (different rounds) → both are counted.

### What does the application produce?

1. A **leaderboard** — each participant's total score, sorted highest to lowest
2. The **total score** across all participants combined
3. **Submits** this leaderboard back to the API, which validates whether the result is correct

### API Rules

| Rule | Detail |
|------|--------|
| Base URL | `https://devapigw.vidalhealthtpa.com/srm-quiz-task` |
| GET endpoint | `/quiz/messages?regNo=2024CS101&poll=0` (poll 0–9) |
| POST endpoint | `/quiz/submit` with the leaderboard JSON |
| Delay | **5 seconds mandatory** wait between each poll |
| Polls | Exactly **10** polls must be made |
| Submit | Only **once** |

---

## Part 2: The Solution

### Architecture Overview

```mermaid
flowchart LR
    A["1️⃣ QuizPoller"] -->|"10 GET calls<br>5s delay each"| B["Validator API"]
    B -->|"JSON responses"| C["2️⃣ EventDeduplicator"]
    C -->|"Remove duplicates"| D["3️⃣ ScoreAggregator"]
    D -->|"Sorted leaderboard"| E["4️⃣ ResultSubmitter"]
    E -->|"POST submit"| B
```

I built a **4-stage pipeline** to solve this. Each stage is explained below.

---

### Stage 1: Polling — `QuizPoller.java`

**What it does:** Calls the API 10 times (poll 0, 1, 2, ... 9) with a 5-second pause between each call.

**How it works:**

```
Loop from poll=0 to poll=9:
    1. Build the URL: /quiz/messages?regNo=2024CS101&poll={current poll number}
    2. Send HTTP GET request
    3. Parse the JSON response into a Java object (PollResponse)
    4. Store the response
    5. Wait 5 seconds (Thread.sleep)
```

**Sample API response:**
```json
{
  "regNo": "2024CS101",
  "setId": "SET_1",
  "pollIndex": 0,
  "events": [
    { "roundId": "R1", "participant": "Alice", "score": 10 },
    { "roundId": "R1", "participant": "Bob", "score": 20 }
  ]
}
```

The `events` array contains the quiz scores. Each poll returns a few events, and across all 10 polls, the application collects **all** the data (including duplicates).

**Key technology:** I used Java's built-in `java.net.http.HttpClient` (no external library needed for HTTP). The Jackson library handles JSON ↔ Java object conversion.

**In my run:** The application received **15 total raw events** across all 10 polls.

---

### Stage 2: Deduplication — `EventDeduplicator.java`

**What it does:** Takes all 15 raw events from all polls and removes duplicates, keeping only unique events.

**How it works:**

The trick lies in `QuizEvent.java`. I overrode two special Java methods:

```java
@Override
public boolean equals(Object o) {
    // Two events are "equal" if they have the same roundId AND participant
    return Objects.equals(roundId, that.roundId) &&
           Objects.equals(participant, that.participant);
}

@Override
public int hashCode() {
    // HashSet uses this to quickly detect duplicates
    return Objects.hash(roundId, participant);
}
```

Then the deduplicator simply adds all events into a `HashSet`:

```java
Set<QuizEvent> uniqueEvents = new LinkedHashSet<>();
for (PollResponse response : responses) {
    uniqueEvents.addAll(response.getEvents());  // HashSet auto-rejects duplicates!
}
```

**Why this works:** A `HashSet` in Java uses `equals()` and `hashCode()` to determine if an element already exists. Since I defined these methods to compare only `(roundId, participant)`, the Set automatically ignores any event where that combination was already seen.

**Visual example:**
```
All 15 raw events across 10 polls:
  ✅ {R1, Alice, 10}     ← first time, KEPT
  ✅ {R1, Bob, 20}       ← first time, KEPT
  ✅ {R2, Alice, 50}     ← first time, KEPT
  ❌ {R1, Alice, 10}     ← (R1, Alice) already seen, REJECTED
  ✅ {R2, Charlie, 30}   ← first time, KEPT
  ❌ {R1, Bob, 20}       ← (R1, Bob) already seen, REJECTED
  ... and so on

Result: 15 raw → 9 unique (6 duplicates removed)
```

---

### Stage 3: Score Aggregation — `ScoreAggregator.java`

**What it does:** Groups the 9 unique events by participant and sums up their scores.

**How it works:**

```java
Map<String, Integer> scoreMap = new LinkedHashMap<>();
for (QuizEvent event : uniqueEvents) {
    scoreMap.merge(event.getParticipant(), event.getScore(), Integer::sum);
}
```

`Map.merge()` is a clean Java method that says: "If this participant already has a score, add to it. If not, start with this score."

**Visual example:**
```
Unique events:
  {R1, Alice, 10}      → Alice: 10
  {R2, Alice, 50}      → Alice: 10 + 50 = 60
  {R3, Alice, 70}      → Alice: 60 + 70 = 130
  ...                   → Alice: ... = 280 (final)

  {R1, Bob, 20}        → Bob: 20
  {R2, Bob, 40}        → Bob: 20 + 40 = 60
  ...                  → Bob: ... = 295 (final)

  {R2, Charlie, 30}    → Charlie: 30
  ...                  → Charlie: ... = 260 (final)
```

Then I **sorted descending** by total score:

```
1. Bob      → 295
2. Alice    → 280
3. Charlie  → 260
─────────────────
TOTAL       → 835
```

---

### Stage 4: Submission — `ResultSubmitter.java`

**What it does:** Sends the final leaderboard to the API via HTTP POST.

**What I submitted:**
```json
{
  "regNo": "2024CS101",
  "leaderboard": [
    { "participant": "Bob", "totalScore": 295 },
    { "participant": "Alice", "totalScore": 280 },
    { "participant": "Charlie", "totalScore": 260 }
  ]
}
```

**Server response:**
```json
{
  "regNo": "2024CS101",
  "totalPollsMade": 410,
  "submittedTotal": 835,
  "attemptCount": 26
}
```

The server accepted the submission with HTTP 200 ✅.

---

### The Main Orchestrator — `QuizLeaderboardApp.java`

This is the entry point (`main` method) that calls everything in order:

```
Step 1: QuizPoller.pollAll()            → Fetch all raw data (15 events)
Step 2: EventDeduplicator.deduplicate() → Remove duplicates (15 → 9)
Step 3: ScoreAggregator.aggregate()     → Sum scores per person (9 → 3 entries)
Step 4: Print leaderboard to console
Step 5: ResultSubmitter.submit()        → POST to API
```

---

## Part 3: The Data Model (POJOs)

These are simple Java classes that map to the JSON structures:

| Class | Maps To | Fields |
|-------|---------|--------|
| `QuizEvent.java` | Each item in `events[]` array | `roundId`, `participant`, `score` |
| `PollResponse.java` | The full GET response | `regNo`, `setId`, `pollIndex`, `events` |
| `LeaderboardEntry.java` | Each item in the submitted leaderboard | `participant`, `totalScore` |
| `SubmitRequest.java` | The POST request body | `regNo`, `leaderboard` |

Jackson (a JSON library) automatically converts between these Java objects and JSON strings using the getter/setter method names.

---

## Part 4: Project Structure

```
bajaj_backend/
├── pom.xml                          ← Maven config (dependencies, Java version)
└── src/main/java/com/quiz/
    ├── QuizLeaderboardApp.java      ← Main entry point
    ├── model/
    │   ├── QuizEvent.java           ← Single quiz event (the star of deduplication)
    │   ├── PollResponse.java        ← API GET response
    │   ├── LeaderboardEntry.java    ← Final leaderboard row
    │   └── SubmitRequest.java       ← API POST body
    └── service/
        ├── QuizPoller.java          ← Stage 1: HTTP polling
        ├── EventDeduplicator.java   ← Stage 2: Remove duplicates
        ├── ScoreAggregator.java     ← Stage 3: Sum scores
        └── ResultSubmitter.java     ← Stage 4: Submit result
```

---

## Part 5: Key Concepts Used

| Concept | Where | Why |
|---------|-------|-----|
| **HashSet deduplication** | `EventDeduplicator` | O(1) duplicate detection using `equals`/`hashCode` |
| **equals/hashCode override** | `QuizEvent` | Defines what makes two events "the same" — the `(roundId, participant)` pair |
| **Map.merge()** | `ScoreAggregator` | Clean way to accumulate scores per participant |
| **JDK HttpClient** | `QuizPoller`, `ResultSubmitter` | Built-in HTTP client (no extra library needed) |
| **Jackson ObjectMapper** | Throughout | JSON ↔ Java object conversion |
| **Thread.sleep(5000)** | `QuizPoller` | Mandatory 5-second delay between polls |
| **Stream API** | `ScoreAggregator` | Sorting leaderboard entries functionally |

---

## Part 6: Final Execution Results

```
╔══════════════════════════════════════════════╗
║              FINAL LEADERBOARD              ║
╠══════════════════════════════════════════════╣
║  Rank Participant               Score       ║
╠══════════════════════════════════════════════╣
║  1    Bob                         295       ║
║  2    Alice                       280       ║
║  3    Charlie                     260       ║
╠══════════════════════════════════════════════╣
║  TOTAL SCORE: 835                           ║
╚══════════════════════════════════════════════╝
```

| Metric | Value |
|--------|-------|
| Polls made | 10 |
| Raw events collected | 15 |
| Duplicates removed | 6 |
| Unique events kept | 9 |
| Participants | 3 |
| Total score | **835** |
| API response | HTTP 200 ✅ |

---

## How to Run

### Prerequisites

- **Java 17+** installed ([Download OpenJDK](https://learn.microsoft.com/en-us/java/openjdk/download))
- **Maven 3.9+** installed ([Download Maven](https://maven.apache.org/download.cgi))
- **Internet connection** (the application calls a live external API)

### Steps

1. **Clone the repository:**
   ```bash
   git clone <repository-url>
   cd bajaj_backend
   ```

2. **Compile the project:**
   ```bash
   mvn clean compile
   ```

3. **Run the application:**
   ```bash
   mvn exec:java -Dexec.mainClass="com.quiz.QuizLeaderboardApp"
   ```

4. **Compile and run in a single command:**
   ```bash
   mvn clean compile exec:java -Dexec.mainClass="com.quiz.QuizLeaderboardApp"
   ```

> **Note:** The application takes approximately **50 seconds** to complete due to the mandatory 5-second delay between each of the 10 polls.

> **Note:** To use a different registration number, update the `REG_NO` constant in `src/main/java/com/quiz/QuizLeaderboardApp.java` (line 24).

---

## Author

**Lakshmi Narasimman**
