package vn.io.vohuydang.noi_tu_backend.game;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;
import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

/**
 * One game of nối từ: who is still in, whose turn it is, until when, and the words played so far.
 * Players take turns in the order given; a player whose time runs out (or who gives up) is out, and the last one in wins.
 * Solo is a two-player game against a bot; rooms with friends will use the same rules with more players.
 *
 * <p>Plain Java: no Spring, no clock, no threads. Every method that depends on time takes {@code now}, so a test can
 * play a whole game in microseconds. Not thread-safe: the caller must handle one game on one thread at a time.
 */
public final class Game {

    private final Dictionary dictionary;
    private final GameRules rules;
    private final List<String> players;
    private final Set<String> out = new HashSet<>();
    private final List<Word> chain = new ArrayList<>();
    private final Set<Word> played = new HashSet<>();
    private int turn;
    private Instant deadline;
    private String winner;

    public Game(Dictionary dictionary, GameRules rules, List<String> players, Instant now) {
        if (players.size() < 2 || Set.copyOf(players).size() != players.size()) {
            throw new IllegalArgumentException("A game needs at least two different players: " + players);
        }
        this.dictionary = dictionary;
        this.rules = rules;
        this.players = List.copyOf(players);
        this.deadline = now.plus(rules.turnTime());
    }

    /** A player sends a word. Only the player whose turn it is may play; the first word of the game can be any word. */
    public PlayResult play(String player, String text, Instant now) {
        if (isFinished()) {
            return new PlayResult.GameOver();
        }
        if (!player.equals(currentPlayer())) {
            return new PlayResult.NotYourTurn();
        }
        if (!now.isBefore(lateLimit())) {
            return new PlayResult.TooLate();
        }
        Optional<Word> found = dictionary.find(text);
        if (found.isEmpty()) {
            return new PlayResult.Rejected(PlayResult.Reason.NOT_IN_DICTIONARY);
        }
        Word word = found.get();
        if (!chain.isEmpty() && !word.first().equals(chain.getLast().last())) {
            return new PlayResult.Rejected(PlayResult.Reason.WRONG_START);
        }
        if (played.contains(word)) {
            return new PlayResult.Rejected(PlayResult.Reason.ALREADY_PLAYED);
        }
        chain.add(word);
        played.add(word);
        passTurn(now);
        return new PlayResult.Accepted(word, currentPlayer(), deadline);
    }

    /**
     * Puts a fixed first word in the chain as if the current player had played it (the daily challenge opens with the
     * same word for everyone), and passes the turn on. Only before any word was played; no dictionary check, since
     * the caller chose the word.
     */
    public void seedFirstWord(Word word, Instant now) {
        if (isFinished() || !chain.isEmpty()) {
            throw new IllegalStateException("The first word can only be seeded into an empty, running game");
        }
        chain.add(word);
        played.add(word);
        passTurn(now);
    }

    /**
     * Called by the timer. If the current player's time (plus grace) is up, they are out and the name is returned;
     * otherwise nothing happens. Safe to call early or twice.
     */
    public Optional<String> timeOut(Instant now) {
        if (isFinished() || now.isBefore(lateLimit())) {
            return Optional.empty();
        }
        String loser = currentPlayer();
        knockOut(loser, now);
        return Optional.of(loser);
    }

    /** A player gives up (a bot with no word left, or a person leaving). Ignored if they are already out. */
    public void resign(String player, Instant now) {
        if (!isFinished() && players.contains(player) && !out.contains(player)) {
            knockOut(player, now);
        }
    }

    public boolean isFinished() {
        return winner != null;
    }

    public Optional<String> winner() {
        return Optional.ofNullable(winner);
    }

    /** Whose turn it is. Meaningless once the game is finished. */
    public String currentPlayer() {
        return players.get(turn);
    }

    /** When the current turn ends, as the players see it (without grace). */
    public Instant deadline() {
        return deadline;
    }

    public List<Word> chain() {
        return List.copyOf(chain);
    }

    public Optional<Word> lastWord() {
        return chain.isEmpty() ? Optional.empty() : Optional.of(chain.getLast());
    }

    public boolean wasPlayed(Word word) {
        return played.contains(word);
    }

    public List<String> players() {
        return players;
    }

    public boolean isOut(String player) {
        return out.contains(player);
    }

    private Instant lateLimit() {
        return deadline.plus(rules.grace());
    }

    private void knockOut(String player, Instant now) {
        boolean wasTheirTurn = player.equals(currentPlayer());
        out.add(player);
        List<String> left = players.stream().filter(p -> !out.contains(p)).toList();
        if (left.size() == 1) {
            winner = left.getFirst();
        } else if (wasTheirTurn) {
            passTurn(now);
        }
    }

    private void passTurn(Instant now) {
        do {
            turn = (turn + 1) % players.size();
        } while (out.contains(players.get(turn)));
        deadline = now.plus(rules.turnTime());
    }
}
