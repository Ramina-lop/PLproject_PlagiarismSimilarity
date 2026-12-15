# Plagiarism & Text Similarity Checker

**Student name:** `Ramina Zununova`
**Group:** `Sca-25B`
**College:** `Ala-Too IT&BUSSINES College`

## Project overview

A console-based Java application that compares two text documents and reports how similar they are. It finds exact copied phrases, shared keywords and suspicious rewritten sentences, and prints a retro "digital investigation" style report that can also be saved to a text file.

## Problem statement

Teachers and students need a quick way to see whether a submitted text overlaps with a source text. Reading both documents line by line is slow and unreliable, so the program calculates several similarity metrics automatically. **It reports textual similarity only; a high score does not prove plagiarism.**

## Main features

- Reads two text files (default `doc_a.txt` and `doc_b.txt`) and survives missing, empty, space-only and identical files.
- Text cleaning: lowercase, punctuation removal (`. , ! ? ; : " ' ( )`), whitespace normalization.
- Stop-word filtering, custom stop-words and an optional blacklist file.
- Word tokens and sliding n-grams (default `n = 3`, configurable).
- Four metrics: Jaccard (words), Jaccard (n-grams), Cosine similarity, Levenshtein similarity.
- **Suspicious Rewrite Detector** (sentence comparison with Levenshtein, configurable threshold, default 0.65): `LIKELY REWRITE` / `PARTIAL PARAPHRASE`.
- Exact matching phrases, shared keywords with frequencies (top 10).
- Risk level from 3-gram Jaccard: LOW (<20%), MODERATE (20-50%), HIGH (>50%) with a system comment.
- ASCII progress bar and identical report in the console and in `report_output.txt`.

## Algorithms used

| Algorithm | Formula / idea | Used for |
|---|---|---|
| **Jaccard similarity** | `J(A,B) = count(A ∩ B) / count(A ∪ B) × 100%` | unique words and unique n-grams (risk level) |
| **Cosine similarity** | `(A·B) / (length(A) × length(B)) × 100%` on word-frequency vectors | similarity that counts repeated words |
| **Levenshtein edit distance** | minimum insertions, deletions, substitutions (2D `int` table); similarity = `1 - distance / longer length` | whole-text metric and the rewrite detector |
| **N-gram generation** | sliding window of `n` words | exact phrases and phrase similarity |

Rewrite detector: split both texts into sentences, compare every sentence of A with the sentences of B (cleaned), keep the best match, skip identical sentences, report pairs with similarity >= threshold. Similarity >= 80% = `LIKELY REWRITE`, otherwise `PARTIAL PARAPHRASE`.

> The example pair from the assignment ("...provide fast lookup times in software applications." / "...give fast lookup times for developers.") has a true similarity of 58.33%, so it appears only if the threshold is lowered to 0.55 or less (see test 14). The shorter pair "Hash maps provide/give fast lookup times." scores 85.71%.

## Data structures used

- `String`, `StringBuilder` - text processing and report building
- `String[]` and `int[][]` - stop-word list, Levenshtein table
- `ArrayList<String>` - words, n-grams, sentences
- `HashSet<String>` - unique words/n-grams, stop-words (Jaccard)
- `HashMap<String, Integer>` - word frequencies (Cosine, shared keywords)

## Project file structure

```
PlagiarismChecker/
├── src/
│   └── Main.java              <- the whole program (35 methods)
├── doc_a.txt                  <- default input A (demo)
├── doc_b.txt                  <- default input B (demo)
├── tests/
│   ├── test01/ ... test14/    <- each: doc_a.txt, doc_b.txt, expected_output.txt
│   │   (test12 also has blacklist.txt)
├── README.md
└── CODE_EXPLANATION.txt       <- full code + explanations (Russian) + defense Q&A
```
`report_output.txt` is created in the project root when you run the program.

## How to run in IntelliJ IDEA

1. **File -> New -> Project**, language **Java**, build system **IntelliJ**, JDK **17 or newer** (tested with 21), no sample code. Name it `PlagiarismChecker`.
2. Right-click the `src` folder -> **New -> Java Class** -> `Main`, then paste the code of `Main.java` (no package line).
3. Put `doc_a.txt` and `doc_b.txt` in the **project root** (next to `src`, not inside it). Copy the `tests` folder there too.
4. Open `Main.java` and click the green arrow next to `public static void main` -> **Run 'Main.main()'**.
5. Answer the questions in the Run window, or press **Enter** to accept each default.

The working directory is the project root, so `doc_a.txt` and `tests/test05/doc_a.txt` work as relative paths (use `/` on every OS).

## How to run test cases

Each folder `tests/testNN/` contains `doc_a.txt`, `doc_b.txt` and `expected_output.txt`. Run the program and enter the paths `tests/testNN/doc_a.txt` and `tests/testNN/doc_b.txt`; press **Enter** for the other questions unless the table lists special settings. Then compare the printed report (or `report_output.txt`) with `expected_output.txt`. The expected files were produced by running this exact program and cross-checked with an independent calculation of every percentage.

| Test | Scenario | Non-default input | 3-gram Jaccard | Verdict | Rewrites found |
|---|---|---|---|---|---|
| 01 | Identical documents | defaults | 100.00% | HIGH SIMILARITY | 0 |
| 02 | Completely different documents | defaults | 0.00% | LOW SIMILARITY | 0 |
| 03 | Partially similar (one shared sentence) | defaults | 16.67% | LOW SIMILARITY | 0 |
| 04 | Copied phrase inside new text | defaults | 25.64% | MODERATE SIMILARITY | 1 |
| 05 | Rewritten sentences | defaults | 19.05% | LOW SIMILARITY | 2 |
| 06 | Document A empty, B has text | defaults | N/A | NOT ENOUGH DATA | 0 |
| 07 | A = spaces/newlines only, B = empty | defaults | N/A | NOT ENOUGH DATA | 0 |
| 08 | Single-word documents (`Java` / `JAVA!!!`) | defaults | 100.00% | HIGH SIMILARITY | 0 |
| 09 | Document shorter than n | defaults | 0.00% | LOW SIMILARITY | 0 |
| 10 | Punctuation, tabs, extra spaces/newlines | defaults | 100.00% | HIGH SIMILARITY | 0 |
| 11 | Repeated words | defaults | 0.00% | LOW SIMILARITY | 0 |
| 12 | Custom stop-words + existing blacklist file | n=2, stop-words `software, fast`, blacklist `tests/test12/blacklist.txt`, threshold `0.5` | 33.33% | MODERATE SIMILARITY | 3 |
| 13 | Missing blacklist file, filter off | n=4, filter `n`, blacklist `tests/test13/missing_blacklist.txt` | 46.15% | MODERATE SIMILARITY | 1 |
| 14 | Rewrite example from the assignment text | threshold `0.55` | 10.00% | LOW SIMILARITY | 1 |

## Screenshots

### Program Start and Questions
![Program start and questions](images/programestart.png)

### Report with Metrics and Risk Level
![Report with metrics and risk level](images/metrixrisk.png)

### Rewrite Detector and Shared Keywords
![Rewrite detector and shared keywords](images/rewritedetector.png)

### Edge Case (Empty Document)
![Edge case (empty document)](images/edgecase.png)



## Presentation

View the full project presentation on Canva: [Open Presentation](https://canva.link/zw6pe4jpdvtma15)

## Video demonstration

Video link: [Watch Video](https://drive.google.com/file/d/1hiG609qYcXIXkFpZ3tEv9OJDg3iw6K--/view?usp=drivesdk)




## Challenges and possible future improvements

**Challenges:** making the Levenshtein table and Cosine formula understandable for beginners; avoiding division by zero for empty texts; splitting sentences with only simple tools; printing decimals with a dot on any computer language setting.

**Possible improvements:** word-level Levenshtein, synonym detection, handling abbreviations and decimal numbers in sentence splitting, comparing more than two documents, reading `.docx`/PDF files, a simple GUI.
