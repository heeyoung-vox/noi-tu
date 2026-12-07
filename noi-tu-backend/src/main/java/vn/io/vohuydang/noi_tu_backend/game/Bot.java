package vn.io.vohuydang.noi_tu_backend.game;

import java.util.Optional;

import vn.io.vohuydang.noi_tu_backend.dictionary.Word;

/** Something that plays a turn for a computer player. */
public interface Bot {

    /** The bot's word for this game's current position, or empty if it has none left (so it gives up). */
    Optional<Word> choose(Game game);
}
