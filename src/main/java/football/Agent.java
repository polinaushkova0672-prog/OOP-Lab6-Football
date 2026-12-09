package football;

import java.util.Random;

/** Стратегия игрока: по наблюдению (см. Game.observe) выбирает действие. */
public interface Agent {
    int chooseAction(int observation, Random rnd);
}
