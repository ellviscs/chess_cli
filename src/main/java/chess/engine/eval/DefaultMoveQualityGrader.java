package chess.engine.eval;

import chess.engine.api.MoveQualityGrader;
import chess.engine.model.EvaluationScore;
import chess.engine.model.MoveGrade;

import java.util.Objects;

/**
 * Penilaian kualitas langkah pemain di mode Puzzle.
 *
 * <p>Kedua skor WAJIB dari sudut pandang pemain (positif = pemain unggul),
 * dan jarak mate keduanya dihitung dari posisi yang sama, yaitu sebelum
 * pemain melangkah.
 */
public class DefaultMoveQualityGrader implements MoveQualityGrader {

    /** Batas atas CPL agar kasus skakmat tidak menghasilkan angka puluhan ribu. */
    public static final int MAX_CENTIPAWN_LOSS = 1_000;

    private static final int EXCELLENT_LIMIT = 25;
    private static final int GOOD_LIMIT = 75;
    private static final int INACCURACY_LIMIT = 150;
    private static final int MISTAKE_LIMIT = 300;

    /** Selisih 2 ply = skakmat yang terpaut satu langkah penuh. */
    private static final int ONE_MOVE_IN_PLIES = 2;

    @Override
    public MoveGrade classify(EvaluationScore bestScore, EvaluationScore playerScore) {
        int loss = computeCentipawnLoss(bestScore, playerScore);

        // Langkah pemain setara atau lebih baik daripada pilihan engine.
        if (loss == 0) {
            return MoveGrade.BEST;
        }

        // Membuang skakmat paksa, meskipun materi masih unggul.
        if (isWinningMate(bestScore) && !isWinningMate(playerScore)) {
            return MoveGrade.BLUNDER;
        }

        // Masuk ke skakmat lawan, padahal sebelumnya bisa dihindari.
        if (isLosingMate(playerScore) && !isLosingMate(bestScore)) {
            return MoveGrade.BLUNDER;
        }

        // Sama-sama skakmat: menang lebih lambat, atau kalah lebih cepat.
        if (bestScore.isMate() && playerScore.isMate()) {
            return loss <= ONE_MOVE_IN_PLIES ? MoveGrade.EXCELLENT : MoveGrade.GOOD;
        }

        return classifyByLoss(loss);
    }

    @Override
    public int computeCentipawnLoss(EvaluationScore bestScore, EvaluationScore playerScore) {
        Objects.requireNonNull(bestScore, "bestScore");
        Objects.requireNonNull(playerScore, "playerScore");

        long difference = (long) bestScore.centipawns() - playerScore.centipawns();
        return (int) Math.max(0, Math.min(difference, MAX_CENTIPAWN_LOSS));
    }

    private static MoveGrade classifyByLoss(int loss) {
        if (loss <= EXCELLENT_LIMIT) {
            return MoveGrade.EXCELLENT;
        }
        if (loss <= GOOD_LIMIT) {
            return MoveGrade.GOOD;
        }
        if (loss <= INACCURACY_LIMIT) {
            return MoveGrade.INACCURACY;
        }
        if (loss <= MISTAKE_LIMIT) {
            return MoveGrade.MISTAKE;
        }
        return MoveGrade.BLUNDER;
    }

    private static boolean isWinningMate(EvaluationScore score) {
        return score.isMate() && score.centipawns() > 0;
    }

    private static boolean isLosingMate(EvaluationScore score) {
        return score.isMate() && score.centipawns() < 0;
    }
}