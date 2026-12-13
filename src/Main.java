import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Scanner;


public class Main {

    // ---------- Constants (values that never change) ----------
    static final String LINE = "====================================================================";
    static final String PUNCTUATION = ".,!?;:\"'()";
    static final String[] DEFAULT_STOP_WORDS = {"the", "is", "at", "which", "a", "an", "and",
            "or", "in", "on", "of", "to", "for", "with"};
    static final String REPORT_FILE = "report_output.txt";
    static final int DEFAULT_NGRAM_SIZE = 3;
    static final double DEFAULT_THRESHOLD = 0.65;      // 65 %
    static final double LIKELY_REWRITE_LEVEL = 0.80;   // 80 % and more = LIKELY REWRITE
    static final int MIN_SENTENCE_WORDS = 3;           // shorter sentences are ignored by the rewrite detector
    static final int MAX_TEXT_LENGTH_FOR_EDIT_DISTANCE = 4000;
    static final int MAX_KEYWORDS_SHOWN = 10;
    static final int BAR_LENGTH = 20;

    // ---------- 1. main ----------
    public static void main(String[] args) {
        Scanner input = new Scanner(System.in);
        printBanner();

        // Step 1: ask the user for all settings (Enter = default value)
        String pathA = askUser(input, "Enter path to source document A [Enter = doc_a.txt]: ", "doc_a.txt");
        String pathB = askUser(input, "Enter path to submitted document B [Enter = doc_b.txt]: ", "doc_b.txt");
        int n = parseNGramSize(askUser(input, "N-gram phrase size [Enter = 3]: ", "3"));
        String filterAnswer = askUser(input, "Filter common stop-words? (y/n) [Enter = y]: ", "y");
        boolean filterOn = !filterAnswer.equalsIgnoreCase("n");
        String extraStopWords = askUser(input, "Extra custom stop-words, comma-separated [Enter = none]: ", "none");
        String blacklistPath = askUser(input, "Custom blacklist file path [Enter = none]: ", "none");
        double threshold = parseThreshold(askUser(input,
                "Suspicious rewrite similarity threshold [Enter = 0.65]: ", "0.65"));
        String saveAnswer = askUser(input, "Save report to " + REPORT_FILE + "? (y/n) [Enter = y]: ", "y");
        boolean wantToSave = !saveAnswer.equalsIgnoreCase("n");
        System.out.println();

        // Step 2: read both files (null means "file not found")
        String textA = readTextFile(pathA);
        String textB = readTextFile(pathB);
        if (textA == null || textB == null) {
            if (textA == null) {
                System.out.println("[ERROR] Cannot open document A: " + pathA);
            }
            if (textB == null) {
                System.out.println("[ERROR] Cannot open document B: " + pathB);
            }
            System.out.println("Program stopped safely. Check the file paths and run it again.");
            input.close();
            return;
        }
        System.out.println("[OK] Files loaded and checked for edge cases.");

        // Step 3: clean the texts and split them into words
        HashSet<String> stopWords = buildStopWords(filterOn, extraStopWords, blacklistPath);
        ArrayList<String> wordsA = prepareWords(textA, stopWords);
        ArrayList<String> wordsB = prepareWords(textB, stopWords);
        System.out.println("[OK] Texts normalized and tokenized.");

        // Step 4: calculate everything and build the report text
        String report = buildReport(pathA, pathB, textA, textB, wordsA, wordsB,
                n, filterOn, stopWords.size(), threshold);
        System.out.println("[OK] Similarity calculations completed.");
        System.out.println("[OK] Rewrite detection completed.");
        System.out.println();

        // Step 5: show the report and (optionally) save the same text to a file
        System.out.print(report);
        if (wantToSave) {
            if (saveReportToFile(REPORT_FILE, report)) {
                System.out.println("[SAVED] Report written to " + REPORT_FILE);
            } else {
                System.out.println("[ERROR] Could not save the report to " + REPORT_FILE);
            }
        }
        input.close();
    }

    // ---------- 2. printBanner ----------
    static void printBanner() {
        System.out.println(LINE);
        System.out.println("  [ PLAGIARISM & TEXT SIMILARITY CHECKER // v1.0-creativity ]");
        System.out.println("  404: Copypasta Not Found. Similarity Engine Loading...");
        System.out.println(LINE);
        System.out.println();
    }

    // ---------- 3. askUser ----------
    static String askUser(Scanner input, String question, String defaultValue) {
        System.out.print("> " + question);
        String answer = "";
        if (input.hasNextLine()) {
            answer = input.nextLine().trim();
        }
        if (answer.length() == 0) {
            return defaultValue;
        }
        return answer;
    }

    // ---------- 4. parseNGramSize ----------
    static int parseNGramSize(String text) {
        try {
            int value = Integer.parseInt(text);
            if (value >= 1) {
                return value;
            }
        } catch (NumberFormatException e) {
            // the text is not a number: we use the default value below
        }
        System.out.println("[WARN] Invalid n-gram size. Using default: " + DEFAULT_NGRAM_SIZE);
        return DEFAULT_NGRAM_SIZE;
    }

    // ---------- 5. parseThreshold ----------
    static double parseThreshold(String text) {
        try {
            double value = Double.parseDouble(text.replace(',', '.'));
            if (value > 0 && value <= 1) {
                return value;
            }
        } catch (NumberFormatException e) {
            // the text is not a number: we use the default value below
        }
        System.out.println("[WARN] Threshold must be a number from 0 to 1. Using default: " + DEFAULT_THRESHOLD);
        return DEFAULT_THRESHOLD;
    }

    // ---------- 6. readTextFile ----------
    static String readTextFile(String path) {
        try {
            File file = new File(path);
            Scanner fileScanner = new Scanner(file);
            StringBuilder text = new StringBuilder();
            while (fileScanner.hasNextLine()) {
                text.append(fileScanner.nextLine());
                text.append("\n");
            }
            fileScanner.close();
            String result = text.toString();
            // remove the invisible BOM character that some editors put at the start of a file
            if (result.length() > 0 && result.charAt(0) == '\uFEFF') {
                result = result.substring(1);
            }
            return result;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    // ---------- 7. saveReportToFile ----------
    static boolean saveReportToFile(String path, String reportText) {
        try {
            PrintWriter writer = new PrintWriter(path);
            writer.print(reportText);
            writer.close();
            return true;
        } catch (FileNotFoundException e) {
            return false;
        }
    }

    // ---------- 8. buildStopWords ----------
    static HashSet<String> buildStopWords(boolean filterOn, String extraStopWords, String blacklistPath) {
        HashSet<String> stopWords = new HashSet<String>();

        // common stop-words (only if the user wants the filter)
        if (filterOn) {
            for (int i = 0; i < DEFAULT_STOP_WORDS.length; i++) {
                stopWords.add(DEFAULT_STOP_WORDS[i]);
            }
        }

        // extra words typed by the user: "word1, word2, word3"
        if (!extraStopWords.equalsIgnoreCase("none")) {
            String[] parts = extraStopWords.split(",");
            for (int i = 0; i < parts.length; i++) {
                String word = cleanText(parts[i]);
                if (word.length() > 0) {
                    stopWords.add(word);
                }
            }
        }

        // optional blacklist file with words to ignore
        if (!blacklistPath.equalsIgnoreCase("none")) {
            String blacklistText = readTextFile(blacklistPath);
            if (blacklistText == null) {
                System.out.println("[INFO] Blacklist file not found. Continuing without it.");
            } else {
                ArrayList<String> blacklistWords = splitIntoWords(cleanText(blacklistText));
                for (int i = 0; i < blacklistWords.size(); i++) {
                    stopWords.add(blacklistWords.get(i));
                }
                System.out.println("[INFO] Blacklist loaded: " + blacklistWords.size() + " word(s).");
            }
        }
        return stopWords;
    }

    // ---------- 9. prepareWords ----------
    static ArrayList<String> prepareWords(String rawText, HashSet<String> stopWords) {
        String cleaned = cleanText(rawText);
        ArrayList<String> words = splitIntoWords(cleaned);
        return removeStopWords(words, stopWords);
    }

    // ---------- 10. cleanText ----------
    static String cleanText(String text) {
        String lower = text.toLowerCase();
        String noPunctuation = removePunctuation(lower);
        return normalizeSpaces(noPunctuation);
    }

    // ---------- 11. removePunctuation ----------
    static String removePunctuation(String text) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (PUNCTUATION.indexOf(c) == -1) {   // -1 means "not a punctuation mark"
                result.append(c);
            }
        }
        return result.toString();
    }

    // ---------- 12. normalizeSpaces ----------
    static String normalizeSpaces(String text) {
        StringBuilder result = new StringBuilder();
        boolean lastWasSpace = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ' || c == '\n' || c == '\t' || c == '\r') {
                if (!lastWasSpace) {
                    result.append(' ');
                    lastWasSpace = true;
                }
            } else {
                result.append(c);
                lastWasSpace = false;
            }
        }
        return result.toString().trim();
    }

    // ---------- 13. splitIntoWords ----------
    static ArrayList<String> splitIntoWords(String cleanedText) {
        ArrayList<String> words = new ArrayList<String>();
        if (cleanedText.length() == 0) {
            return words;               // empty text -> empty list
        }
        String[] parts = cleanedText.split(" ");
        for (int i = 0; i < parts.length; i++) {
            words.add(parts[i]);
        }
        return words;
    }

    // ---------- 14. removeStopWords ----------
    static ArrayList<String> removeStopWords(ArrayList<String> words, HashSet<String> stopWords) {
        ArrayList<String> result = new ArrayList<String>();
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            if (!stopWords.contains(word)) {
                result.add(word);
            }
        }
        return result;
    }

    // ---------- 15. joinWords ----------
    // Joins words from index "from" (included) to index "to" (excluded) into one string.
    static String joinWords(ArrayList<String> words, int from, int to) {
        StringBuilder result = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (i > from) {
                result.append(" ");
            }
            result.append(words.get(i));
        }
        return result.toString();
    }

    // ---------- 16. generateNGrams ----------
    static ArrayList<String> generateNGrams(ArrayList<String> words, int n) {
        ArrayList<String> grams = new ArrayList<String>();
        if (words.size() == 0) {
            return grams;                                   // no words -> no n-grams
        }
        if (words.size() < n) {
            grams.add(joinWords(words, 0, words.size()));   // short text: the whole text is one phrase
            return grams;
        }
        for (int start = 0; start <= words.size() - n; start++) {
            grams.add(joinWords(words, start, start + n));
        }
        return grams;
    }

    // ---------- 17. toSet ----------
    static HashSet<String> toSet(ArrayList<String> list) {
        HashSet<String> set = new HashSet<String>();
        for (int i = 0; i < list.size(); i++) {
            set.add(list.get(i));       // a HashSet keeps only unique values
        }
        return set;
    }

    // ---------- 18. countCommon ----------
    static int countCommon(HashSet<String> setA, HashSet<String> setB) {
        int common = 0;
        for (String item : setA) {
            if (setB.contains(item)) {
                common++;
            }
        }
        return common;
    }

    // ---------- 19. jaccardSimilarity ----------
    // J(A,B) = |A intersection B| / |A union B| * 100
    static double jaccardSimilarity(HashSet<String> setA, HashSet<String> setB) {
        int common = countCommon(setA, setB);
        int unionSize = setA.size() + setB.size() - common;
        if (unionSize == 0) {
            return 0.0;                 // both sets are empty: avoid division by zero
        }
        return (double) common / unionSize * 100;
    }

    // ---------- 20. countFrequencies ----------
    static HashMap<String, Integer> countFrequencies(ArrayList<String> words) {
        HashMap<String, Integer> frequencies = new HashMap<String, Integer>();
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            if (frequencies.containsKey(word)) {
                frequencies.put(word, frequencies.get(word) + 1);
            } else {
                frequencies.put(word, 1);
            }
        }
        return frequencies;
    }

    // ---------- 21. vectorLength ----------
    // Length of a frequency vector = square root of (sum of squared frequencies)
    static double vectorLength(HashMap<String, Integer> frequencies) {
        int sumOfSquares = 0;
        for (String word : frequencies.keySet()) {
            int count = frequencies.get(word);
            sumOfSquares = sumOfSquares + count * count;
        }
        return Math.sqrt(sumOfSquares);
    }

    // ---------- 22. cosineSimilarity ----------
    // cos(A,B) = (A . B) / (|A| * |B|) * 100
    static double cosineSimilarity(HashMap<String, Integer> freqA, HashMap<String, Integer> freqB) {
        int dotProduct = 0;
        for (String word : freqA.keySet()) {
            if (freqB.containsKey(word)) {
                dotProduct = dotProduct + freqA.get(word) * freqB.get(word);
            }
        }
        double lengthA = vectorLength(freqA);
        double lengthB = vectorLength(freqB);
        if (lengthA == 0 || lengthB == 0) {
            return 0.0;                 // an empty vector: avoid division by zero
        }
        return dotProduct / (lengthA * lengthB) * 100;
    }

    // ---------- 23. levenshteinDistance ----------
    static int levenshteinDistance(String a, String b) {
        int lengthA = a.length();
        int lengthB = b.length();
        int[][] table = new int[lengthA + 1][lengthB + 1];

        // first column: turning a prefix of A into an empty string needs i deletions
        for (int i = 0; i <= lengthA; i++) {
            table[i][0] = i;
        }
        // first row: turning an empty string into a prefix of B needs j insertions
        for (int j = 0; j <= lengthB; j++) {
            table[0][j] = j;
        }

        // fill the rest of the table
        for (int i = 1; i <= lengthA; i++) {
            for (int j = 1; j <= lengthB; j++) {
                int cost = 1;
                if (a.charAt(i - 1) == b.charAt(j - 1)) {
                    cost = 0;           // same characters: no substitution needed
                }
                int deletion = table[i - 1][j] + 1;
                int insertion = table[i][j - 1] + 1;
                int substitution = table[i - 1][j - 1] + cost;
                table[i][j] = Math.min(deletion, Math.min(insertion, substitution));
            }
        }
        return table[lengthA][lengthB];
    }

    // ---------- 24. editSimilarity ----------
    // Returns a number from 0.0 to 1.0:  1 - distance / (length of the longer text)
    static double editSimilarity(int distance, int lengthA, int lengthB) {
        int longest = Math.max(lengthA, lengthB);
        if (longest == 0) {
            return 1.0;                 // two empty strings are identical
        }
        return 1.0 - (double) distance / longest;
    }

    // ---------- 25. splitIntoSentences ----------
    static ArrayList<String> splitIntoSentences(String rawText) {
        ArrayList<String> sentences = new ArrayList<String>();
        String text = normalizeSpaces(rawText);
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            current.append(c);
            if (c == '.' || c == '!' || c == '?') {      // end of a sentence
                String sentence = current.toString().trim();
                if (sentence.length() > 0) {
                    sentences.add(sentence);
                }
                current = new StringBuilder();
            }
        }
        String rest = current.toString().trim();        // text after the last punctuation mark
        if (rest.length() > 0) {
            sentences.add(rest);
        }
        return sentences;
    }

    // ---------- 26. detectRewrites ----------
    // Returns one text block for every suspicious pair of sentences.
    static ArrayList<String> detectRewrites(String textA, String textB, double threshold) {
        ArrayList<String> results = new ArrayList<String>();
        ArrayList<String> sentencesA = splitIntoSentences(textA);
        ArrayList<String> sentencesB = splitIntoSentences(textB);

        // clean every sentence of B only once
        ArrayList<String> cleanB = new ArrayList<String>();
        for (int j = 0; j < sentencesB.size(); j++) {
            cleanB.add(cleanText(sentencesB.get(j)));
        }

        ArrayList<String> alreadyChecked = new ArrayList<String>();   // avoids repeated sentences of A

        for (int i = 0; i < sentencesA.size(); i++) {
            String cleanA = cleanText(sentencesA.get(i));
            if (splitIntoWords(cleanA).size() < MIN_SENTENCE_WORDS || alreadyChecked.contains(cleanA)) {
                continue;               // too short or already checked
            }
            alreadyChecked.add(cleanA);

            boolean hasIdenticalSentence = false;
            int bestIndex = -1;
            int bestDistance = 0;
            double bestSimilarity = 0.0;

            // find the most similar sentence of B
            for (int j = 0; j < cleanB.size(); j++) {
                String candidate = cleanB.get(j);
                if (splitIntoWords(candidate).size() < MIN_SENTENCE_WORDS) {
                    continue;
                }
                if (cleanA.equals(candidate)) {
                    hasIdenticalSentence = true;   // exact copy: it belongs to the exact-match section
                    break;
                }
                int distance = levenshteinDistance(cleanA, candidate);
                double similarity = editSimilarity(distance, cleanA.length(), candidate.length());
                if (similarity > bestSimilarity) {
                    bestSimilarity = similarity;
                    bestDistance = distance;
                    bestIndex = j;
                }
            }

            if (!hasIdenticalSentence && bestIndex >= 0 && bestSimilarity >= threshold) {
                String status = "PARTIAL PARAPHRASE";
                if (bestSimilarity >= LIKELY_REWRITE_LEVEL) {
                    status = "LIKELY REWRITE";
                }
                String block = "A: \"" + sentencesA.get(i) + "\"\n"
                        + "B: \"" + sentencesB.get(bestIndex) + "\"\n"
                        + "Edit distance: " + bestDistance + "\n"
                        + "Similarity: " + formatPercent(bestSimilarity * 100) + "%\n"
                        + "Status: " + status + "\n";
                results.add(block);
            }
        }
        return results;
    }

    // ---------- 27. findCommonNGrams ----------
    // Phrases that exist in both documents, without duplicates, in the order of document A.
    static ArrayList<String> findCommonNGrams(ArrayList<String> gramsA, HashSet<String> uniqueGramsB) {
        ArrayList<String> common = new ArrayList<String>();
        for (int i = 0; i < gramsA.size(); i++) {
            String gram = gramsA.get(i);
            if (uniqueGramsB.contains(gram) && !common.contains(gram)) {
                common.add(gram);
            }
        }
        return common;
    }

    // ---------- 28. findSharedKeywords ----------
    // Words that exist in both documents, sorted by total frequency (bubble sort).
    static ArrayList<String> findSharedKeywords(HashMap<String, Integer> freqA, HashMap<String, Integer> freqB) {
        ArrayList<String> shared = new ArrayList<String>();
        for (String word : freqA.keySet()) {
            if (freqB.containsKey(word)) {
                shared.add(word);
            }
        }

        // bubble sort: bigger total frequency first; equal frequency -> alphabetical order
        for (int i = 0; i < shared.size() - 1; i++) {
            for (int j = 0; j < shared.size() - 1 - i; j++) {
                String first = shared.get(j);
                String second = shared.get(j + 1);
                int totalFirst = freqA.get(first) + freqB.get(first);
                int totalSecond = freqA.get(second) + freqB.get(second);
                boolean needSwap = false;
                if (totalSecond > totalFirst) {
                    needSwap = true;
                } else if (totalSecond == totalFirst && second.compareTo(first) < 0) {
                    needSwap = true;
                }
                if (needSwap) {
                    shared.set(j, second);
                    shared.set(j + 1, first);
                }
            }
        }
        return shared;
    }

    // ---------- 29. getRiskLevel ----------
    static String getRiskLevel(double gramPercent, boolean canCompare) {
        if (!canCompare) {
            return "UNKNOWN";
        } else if (gramPercent < 20) {
            return "LOW";
        } else if (gramPercent <= 50) {
            return "MODERATE";
        } else {
            return "HIGH";
        }
    }

    // ---------- 30. getRiskComment ----------
    static String getRiskComment(String riskLevel) {
        switch (riskLevel) {
            case "LOW":
                return "All clear. The documents have very little in common. Nothing suspicious detected.";
            case "MODERATE":
                return "Something feels familiar. There are noticeable similarities worth reviewing.";
            case "HIGH":
                return "ALERT! Significant textual overlap detected. A closer investigation is recommended.";
            default:
                return "No verdict. At least one document has no usable words, so there is nothing to compare.";
        }
    }

    // ---------- 31. makeProgressBar ----------
    static String makeProgressBar(double percent) {
        int filled = (int) Math.round(percent / 100 * BAR_LENGTH);
        if (filled > BAR_LENGTH) {
            filled = BAR_LENGTH;
        }
        if (filled < 0) {
            filled = 0;
        }
        return "[" + repeatChar('#', filled) + repeatChar('-', BAR_LENGTH - filled) + "] "
                + formatPercent(percent) + "%";
    }

    // ---------- 32. formatPercent ----------
    // Rounds to 2 decimal places and always uses a dot (no matter the computer language settings).
    static String formatPercent(double value) {
        long rounded = Math.round(value * 100);
        long whole = rounded / 100;
        long fraction = rounded % 100;
        String fractionText = "" + fraction;
        if (fraction < 10) {
            fractionText = "0" + fraction;
        }
        return whole + "." + fractionText;
    }

    // ---------- 33. padRight ----------
    static String padRight(String text, int width) {
        String result = text;
        while (result.length() < width) {
            result = result + " ";
        }
        return result;
    }

    // ---------- 34. repeatChar ----------
    static String repeatChar(char symbol, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) {
            result.append(symbol);
        }
        return result.toString();
    }

    // ---------- 35. buildReport ----------
    static String buildReport(String pathA, String pathB, String textA, String textB,
                              ArrayList<String> wordsA, ArrayList<String> wordsB,
                              int n, boolean filterOn, int stopWordCount, double threshold) {

        boolean canCompare = wordsA.size() > 0 && wordsB.size() > 0;

        // --- prepare sets, n-grams, frequencies ---
        HashSet<String> uniqueWordsA = toSet(wordsA);
        HashSet<String> uniqueWordsB = toSet(wordsB);
        ArrayList<String> gramsA = generateNGrams(wordsA, n);
        ArrayList<String> gramsB = generateNGrams(wordsB, n);
        HashSet<String> uniqueGramsA = toSet(gramsA);
        HashSet<String> uniqueGramsB = toSet(gramsB);
        HashMap<String, Integer> freqA = countFrequencies(wordsA);
        HashMap<String, Integer> freqB = countFrequencies(wordsB);
        String joinedA = joinWords(wordsA, 0, wordsA.size());
        String joinedB = joinWords(wordsB, 0, wordsB.size());

        int commonWords = countCommon(uniqueWordsA, uniqueWordsB);
        int commonGrams = countCommon(uniqueGramsA, uniqueGramsB);
        int totalWords = uniqueWordsA.size() + uniqueWordsB.size() - commonWords;
        int totalGrams = uniqueGramsA.size() + uniqueGramsB.size() - commonGrams;

        // --- calculate the similarity metrics (only if both documents have words) ---
        double gramJaccard = 0.0;
        String wordText = "N/A";
        String gramText = "N/A";
        String cosineText = "N/A";
        String editText = "N/A";
        String editDetail = "not calculated";
        if (canCompare) {
            double wordJaccard = jaccardSimilarity(uniqueWordsA, uniqueWordsB);
            gramJaccard = jaccardSimilarity(uniqueGramsA, uniqueGramsB);
            double cosine = cosineSimilarity(freqA, freqB);
            wordText = formatPercent(wordJaccard) + "%";
            gramText = formatPercent(gramJaccard) + "%";
            cosineText = formatPercent(cosine) + "%";
            if (joinedA.length() <= MAX_TEXT_LENGTH_FOR_EDIT_DISTANCE
                    && joinedB.length() <= MAX_TEXT_LENGTH_FOR_EDIT_DISTANCE) {
                int distance = levenshteinDistance(joinedA, joinedB);
                double editPercent = editSimilarity(distance, joinedA.length(), joinedB.length()) * 100;
                editText = formatPercent(editPercent) + "%";
                editDetail = distance + " edits (whole cleaned text)";
            } else {
                editText = "skipped";
                editDetail = "texts are longer than " + MAX_TEXT_LENGTH_FOR_EDIT_DISTANCE + " characters";
            }
        }

        // --- other results ---
        String riskLevel = getRiskLevel(gramJaccard, canCompare);
        String verdict = riskLevel + " SIMILARITY";
        if (riskLevel.equals("UNKNOWN")) {
            verdict = "NOT ENOUGH DATA";
        }
        ArrayList<String> commonPhrases = findCommonNGrams(gramsA, uniqueGramsB);
        ArrayList<String> rewrites = detectRewrites(textA, textB, threshold);
        ArrayList<String> sharedWords = findSharedKeywords(freqA, freqB);

        // --- notes about special situations (edge cases) ---
        ArrayList<String> notes = new ArrayList<String>();
        if (wordsA.size() == 0) {
            notes.add("Document A has no usable words (empty, only spaces, or only stop-words).");
        }
        if (wordsB.size() == 0) {
            notes.add("Document B has no usable words (empty, only spaces, or only stop-words).");
        }
        if (!canCompare) {
            notes.add("Metrics are not calculated because there is nothing to compare.");
        }
        if (canCompare && joinedA.equals(joinedB)) {
            notes.add("The documents are identical after cleaning and stop-word filtering.");
        }
        if (wordsA.size() > 0 && wordsA.size() < n) {
            notes.add("Document A has only " + wordsA.size() + " word(s), fewer than n = " + n
                    + ". The whole text is used as one phrase.");
        }
        if (wordsB.size() > 0 && wordsB.size() < n) {
            notes.add("Document B has only " + wordsB.size() + " word(s), fewer than n = " + n
                    + ". The whole text is used as one phrase.");
        }

        // --- build the report text ---
        StringBuilder report = new StringBuilder();
        report.append(LINE + "\n");
        report.append("                 PLAGIARISM & SIMILARITY REPORT\n");
        report.append(LINE + "\n\n");
        report.append("Document A: " + pathA + "  (" + wordsA.size() + " words after cleaning)\n");
        report.append("Document B: " + pathB + "  (" + wordsB.size() + " words after cleaning)\n");
        String filterText = "OFF";
        if (filterOn) {
            filterText = "ON";
        }
        report.append("Settings: n-gram size = " + n + " | stop-word filter = " + filterText
                + " | ignored words = " + stopWordCount
                + " | rewrite threshold = " + formatPercent(threshold * 100) + "%\n\n");

        if (notes.size() > 0) {
            report.append("--- NOTES ---\n\n");
            for (int i = 0; i < notes.size(); i++) {
                report.append("[!] " + notes.get(i) + "\n");
            }
            report.append("\n");
        }

        report.append("--- CORE SIMILARITY METRICS ---\n\n");
        report.append(padRight("Unique Words (Jaccard):", 30) + wordText + "\n");
        report.append(padRight(n + "-Gram Phrases (Jaccard):", 30) + gramText + "\n");
        report.append(padRight("Frequency Vector (Cosine):", 30) + cosineText + "\n");
        report.append(padRight("Whole Text (Levenshtein):", 30) + editText + "\n\n");
        report.append("Details:\n");
        report.append(padRight("  Unique words", 18) + ": A = " + uniqueWordsA.size() + ", B = " + uniqueWordsB.size()
                + ", common = " + commonWords + ", total unique = " + totalWords + "\n");
        report.append(padRight("  Unique " + n + "-grams", 18) + ": A = " + uniqueGramsA.size() + ", B = " + uniqueGramsB.size()
                + ", common = " + commonGrams + ", total unique = " + totalGrams + "\n");
        report.append(padRight("  Edit distance", 18) + ": " + editDetail + "\n\n");

        report.append(n + "-Gram Similarity Meter:\n");
        if (canCompare) {
            report.append(makeProgressBar(gramJaccard) + "\n\n");
        } else {
            report.append("[ not available ]\n\n");
        }
        report.append("Risk levels:\n");
        report.append("LOW <20% | MODERATE 20-50% | HIGH >50%\n\n");
        report.append("VERDICT: " + verdict + "\n\n");
        report.append("System Note:\n");
        report.append("\"" + getRiskComment(riskLevel) + "\"\n\n");

        report.append("--- EXACT MATCHED PHRASES ---\n\n");
        if (commonPhrases.size() == 0) {
            report.append("No exact matching phrases found.\n");
        } else {
            for (int i = 0; i < commonPhrases.size(); i++) {
                report.append((i + 1) + ". \"" + commonPhrases.get(i) + "\"\n");
            }
            report.append("\nTotal unique matching phrases: " + commonPhrases.size() + "\n");
        }
        report.append("\n");

        report.append("--- REWRITE DETECTOR ---\n\n");
        if (rewrites.size() == 0) {
            report.append("No suspicious rewrites found.\n\n");
        } else {
            report.append("Found potentially rewritten fragments:\n\n");
            for (int i = 0; i < rewrites.size(); i++) {
                report.append(rewrites.get(i) + "\n");   // blank line after every fragment
            }
        }

        report.append("--- SHARED KEYWORDS ---\n\n");
        if (sharedWords.size() == 0) {
            report.append("No shared keywords found.\n");
        } else {
            int shown = Math.min(sharedWords.size(), MAX_KEYWORDS_SHOWN);
            int width = 0;
            for (int i = 0; i < shown; i++) {
                width = Math.max(width, sharedWords.get(i).length());
            }
            for (int i = 0; i < shown; i++) {
                String word = sharedWords.get(i);
                report.append(padRight(word, width) + " - A: " + freqA.get(word)
                        + ", B: " + freqB.get(word) + "\n");
            }
            if (sharedWords.size() > shown) {
                report.append("... and " + (sharedWords.size() - shown) + " more shared word(s).\n");
            }
        }
        report.append("\n");

        report.append("Reminder: similarity does not prove plagiarism. This tool only reports textual overlap.\n\n");
        report.append(LINE + "\n");
        return report.toString();
    }
}
