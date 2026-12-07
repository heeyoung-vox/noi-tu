package vn.io.vohuydang.noi_tu_backend.daily;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;

@Configuration
class DailyConfig {

    @Bean
    DailyChallenge dailyChallenge(Dictionary dictionary, Clock clock) {
        return new DailyChallenge(dictionary, clock);
    }
}
