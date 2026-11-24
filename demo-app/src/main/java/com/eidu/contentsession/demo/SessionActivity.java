package com.eidu.contentsession.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import com.eidu.integration.ContentSessionOutcome;
import com.eidu.integration.RunContentSessionRequest;
import com.eidu.integration.RunContentSessionResult;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * The content session: the one activity that handles {@code LAUNCH_CONTENT_SESSION}.
 *
 * <p>Where each part of the contract happens:
 *
 * <ul>
 *   <li><b>Reading the launch:</b> {@link #onCreate}.
 *   <li><b>Time and inactivity:</b> {@link SessionClock}, driven from {@link #onResume}, {@link
 *       #onPause}, {@link #dispatchTouchEvent} and {@link #tick}.
 *   <li><b>Progress records:</b> {@link Progress}, read in {@link #onCreate} and written in {@link
 *       #endSession}.
 *   <li><b>additionalData:</b> {@link SessionReport}, filled in {@link #onAnswer} and {@link
 *       #endRound}.
 *   <li><b>Ending:</b> {@link #endSession}, the only place that sets a result. Every ending goes
 *       through it: time up and inactivity ({@link #tick}), the exit control and the back button
 *       ({@code Abort}), passing the last lesson ({@code ContentComplete}) and lesson files that
 *       can't be loaded ({@code Error}).
 * </ul>
 */
public class SessionActivity extends Activity {

    private static final long TICK_MS = 100;
    private static final long NEXT_QUESTION_DELAY_MS = 700;
    private static final long PASSED_DELAY_MS = 450;
    private static final long ROUND_END_SHOWN_MS = 1800;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private RunContentSessionRequest request;
    private SessionClock clock;
    private Progress progress;
    private SessionReport report;
    private Lessons lessons;
    private LessonAssets assets;
    private Sounds sounds;
    private boolean ended = false;
    private boolean breakNextLesson = false;

    private FrameLayout content;
    private TextView timeLeft;

    @Nullable private AlertDialog dialog;
    @Nullable private Round round;
    @Nullable private SessionReport.Activity roundActivity;
    @Nullable private RoundScreen roundScreen;
    @Nullable private Question question;
    private boolean awaitingAnswer = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Read the launch. A broken launch ends at once with Error, rather than crashing.
        try {
            request = RunContentSessionRequest.fromIntent(getIntent());
        } catch (IllegalArgumentException e) {
            finishWith(
                    RunContentSessionResult.of(ContentSessionOutcome.Error, 0)
                            .withErrorDetails(stackTrace(e)));
            return;
        }
        if (request == null) {
            finish(); // Not a content session launch.
            return;
        }

        // 2. Count foreground time from the values the school app sent.
        clock =
                new SessionClock(
                        SystemClock::elapsedRealtime,
                        request.remainingForegroundTimeInMs,
                        request.inactivityTimeoutInMs);

        // 3. Continue where the learner left off, on any device.
        String grade = request.learningScopes.grade;
        progress = Progress.fromRecords(request.progressRecords, grade);
        report = new SessionReport(appVersion(), grade, progress.lesson);

        setContentView(R.layout.activity_session);
        content = findViewById(R.id.content);
        timeLeft = findViewById(R.id.time_left);
        TextView gradeView = findViewById(R.id.grade);
        gradeView.setText(gradeLabel(grade));
        findViewById(R.id.exit)
                .setOnClickListener(v -> endSession(ContentSessionOutcome.Abort, null));
        findViewById(R.id.twiga)
                .setOnLongClickListener(
                        v -> {
                            showDeveloperMenu();
                            return true;
                        });
        updateTimeLeft();

        assets = new LessonAssets(getAssets());
        sounds = new Sounds(getAssets());
        try {
            lessons = assets.loadLessons();
        } catch (IOException e) {
            endSession(ContentSessionOutcome.Error, e);
            return;
        }
        showMap();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (clock == null || ended) return;
        clock.resume();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (clock == null) return;
        clock.pause();
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (sounds != null) sounds.release();
        super.onDestroy();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (clock != null) clock.touch();
        return super.dispatchTouchEvent(event);
    }

    /** The system back button ends the session like the exit control. */
    @Override
    @SuppressWarnings(
            "deprecation") // Still called while the app doesn't opt in to predictive back.
    public void onBackPressed() {
        if (clock == null) super.onBackPressed();
        else endSession(ContentSessionOutcome.Abort, null);
    }

    /** Checks time and inactivity while the activity is resumed. */
    private final Runnable tick =
            new Runnable() {
                @Override
                public void run() {
                    if (ended) return;
                    ContentSessionOutcome due = clock.dueOutcome();
                    if (due != null) {
                        endSession(due, null);
                        return;
                    }
                    updateTimeLeft();
                    if (round != null && roundScreen != null) {
                        long now = clock.foregroundDurationInMs();
                        roundScreen.setTimeLeft(round.timeLeftFraction(now));
                        if (round.outcomeAt(now) == Round.Outcome.NotPassed)
                            endRound(Round.Outcome.NotPassed);
                    }
                    handler.postDelayed(this, TICK_MS);
                }
            };

    private void showMap() {
        round = null;
        roundActivity = null;
        roundScreen = null;
        question = null;
        awaitingAnswer = false;
        showScreen(
                MapScreen.create(
                        this,
                        lessons,
                        progress,
                        new MapScreen.Listener() {
                            @Override
                            public void onPlay() {
                                startRound();
                            }

                            @Override
                            public void onStartOver() {
                                confirmStartOver();
                            }

                            @Override
                            public void onAllDone() {
                                endSession(ContentSessionOutcome.ContentComplete, null);
                            }
                        }));
    }

    private void startRound() {
        if (ended || round != null || progress.isAllDone()) return;
        Lessons.Lesson lesson = lessons.lesson(progress.lesson);
        Map<String, Bitmap> pictures;
        try {
            pictures = assets.loadPictures(lesson, breakNextLesson);
        } catch (IOException e) {
            // The lesson's files are missing or broken: the learner can't continue.
            endSession(ContentSessionOutcome.Error, e);
            return;
        }
        long now = clock.foregroundDurationInMs();
        round = new Round(lesson, now, lessons.roundDurationInMs, lessons.correctToPass);
        roundActivity = report.startActivity(lesson.id, now);
        roundScreen =
                new RoundScreen(this, lesson, pictures, lessons.correctToPass, this::onAnswer);
        showScreen(roundScreen.view());
        sounds.play(Sounds.Sound.tap);
        nextQuestion();
    }

    private void nextQuestion() {
        if (round == null || roundScreen == null) return;
        question = Question.next(round.lesson, question, random);
        roundScreen.show(question);
        awaitingAnswer = true;
    }

    private void onAnswer(int index) {
        if (!awaitingAnswer || ended || round == null || question == null) return;
        awaitingAnswer = false;
        Round current = round;
        long now = clock.foregroundDurationInMs();
        long time = current.elapsedInMs(now);
        boolean right = index == question.correctIndex;
        roundActivity.tap(time, "answer" + index);
        roundActivity.evaluation(
                time, question.label(), String.valueOf(question.choices.get(index)), right);
        current.answer(right, now);
        sounds.play(right ? Sounds.Sound.right : Sounds.Sound.wrong);
        roundScreen.showAnswer(index, right, current.correct());

        if (current.outcomeAt(now) == Round.Outcome.Passed)
            handler.postDelayed(
                    () -> {
                        if (round == current) endRound(Round.Outcome.Passed);
                    },
                    PASSED_DELAY_MS);
        else
            handler.postDelayed(
                    () -> {
                        if (round == current
                                && current.outcomeAt(clock.foregroundDurationInMs()) == null)
                            nextQuestion();
                    },
                    NEXT_QUESTION_DELAY_MS);
    }

    private void endRound(@NonNull Round.Outcome outcome) {
        if (round == null || roundActivity == null || roundScreen == null) return;
        long now = clock.foregroundDurationInMs();
        roundActivity.finish(outcome, round, round.elapsedInMs(now));
        awaitingAnswer = false;
        round = null;

        String message;
        if (outcome == Round.Outcome.Passed) {
            int passed = progress.lesson;
            progress = progress.afterPassing();
            sounds.play(Sounds.Sound.cheer);
            message =
                    progress.isAllDone()
                            ? getString(R.string.round_all_done)
                            : getString(R.string.round_passed, passed);
        } else {
            message = getString(R.string.round_not_passed);
        }
        roundScreen.showEnd(outcome == Round.Outcome.Passed, message);
        handler.postDelayed(
                () -> {
                    if (ended) return;
                    // Passing the last lesson: this app has nothing more to offer the learner.
                    if (progress.isAllDone())
                        endSession(ContentSessionOutcome.ContentComplete, null);
                    else showMap();
                },
                ROUND_END_SHOWN_MS);
    }

    private void confirmStartOver() {
        int start = Progress.startLesson(request.learningScopes.grade);
        show(
                new AlertDialog.Builder(this)
                        .setTitle(R.string.start_over_title)
                        .setMessage(getString(R.string.start_over_message, start))
                        .setPositiveButton(
                                R.string.start_over,
                                (dialog, which) -> {
                                    if (ended) return;
                                    progress = progress.startedOver(request.learningScopes.grade);
                                    showMap();
                                })
                        .setNegativeButton(R.string.cancel, null));
    }

    private void showDeveloperMenu() {
        String[] items = {
            getString(R.string.developer_simulate_problem),
            getString(R.string.developer_show_launch)
        };
        show(
                new AlertDialog.Builder(this)
                        .setTitle(R.string.developer_menu)
                        .setItems(
                                items,
                                (dialog, which) -> {
                                    if (which == 0) {
                                        simulateProblemInNextLesson();
                                        Toast.makeText(
                                                        this,
                                                        R.string.developer_problem_armed,
                                                        Toast.LENGTH_LONG)
                                                .show();
                                    } else {
                                        showLaunch();
                                    }
                                }));
    }

    private void showLaunch() {
        String text =
                getString(
                        R.string.developer_launch,
                        request.contentSessionId,
                        String.valueOf(request.learningScopes.grade),
                        request.remainingForegroundTimeInMs / 1000,
                        request.inactivityTimeoutInMs / 1000,
                        request.progressRecords.size(),
                        progress.toRecord());
        show(
                new AlertDialog.Builder(this)
                        .setTitle(R.string.developer_show_launch)
                        .setMessage(text)
                        .setPositiveButton(android.R.string.ok, null));
    }

    private void show(@NonNull AlertDialog.Builder builder) {
        if (dialog != null) dialog.dismiss();
        dialog = builder.show();
    }

    /**
     * Ends the session: the only place that sets the result. Always {@code RESULT_OK} with a
     * result, also for {@code Error}.
     */
    private void endSession(@NonNull ContentSessionOutcome outcome, @Nullable Throwable error) {
        if (ended) return;
        ended = true;
        handler.removeCallbacksAndMessages(null);
        if (dialog != null) dialog.dismiss();
        long foreground = clock.foregroundDurationInMs();
        if (round != null && roundActivity != null)
            roundActivity.finish(Round.Outcome.Interrupted, round, round.elapsedInMs(foreground));

        RunContentSessionResult result =
                RunContentSessionResult.of(outcome, foreground)
                        .withAdditionalData(report.toJson(progress.lesson, progress.resets))
                        .withProgressRecord(progress.toRecord());
        if (error != null) result = result.withErrorDetails(stackTrace(error));
        finishWith(result);
    }

    private void finishWith(@NonNull RunContentSessionResult result) {
        setResult(RESULT_OK, result.toIntent());
        finish();
    }

    private void showScreen(@NonNull View screen) {
        content.removeAllViews();
        content.addView(screen);
    }

    private void updateTimeLeft() {
        long seconds = (clock.timeLeftInMs() + 999) / 1000;
        timeLeft.setText(
                getString(
                        R.string.time_left,
                        String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)));
    }

    private String gradeLabel(@Nullable String grade) {
        if (grade == null) return getString(R.string.no_grade);
        if (grade.startsWith("Grade")) return getString(R.string.grade, grade.substring(5));
        return grade;
    }

    @SuppressWarnings("deprecation") // The flags overload replacing it needs API 33.
    private String appVersion() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return name != null ? name : "unknown";
        } catch (PackageManager.NameNotFoundException e) {
            return "unknown";
        }
    }

    private static String stackTrace(@NonNull Throwable error) {
        StringWriter text = new StringWriter();
        error.printStackTrace(new PrintWriter(text));
        return text.toString();
    }

    /**
     * Makes the next lesson load a picture that doesn't exist, so the session ends with {@code
     * Error} through the same code as a real missing file. From the developer menu.
     */
    void simulateProblemInNextLesson() {
        breakNextLesson = true;
    }

    /** The question waiting for an answer, or null between questions. For instrumented tests. */
    @VisibleForTesting
    @Nullable
    Question currentQuestion() {
        return awaitingAnswer ? question : null;
    }
}
