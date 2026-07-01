#!/usr/bin/env python3
"""Touchless cursor and zoom control driven by webcam hand gestures.

Single hand:
  - Index fingertip position drives the mouse cursor.
  - Pinching thumb + index together presses and holds the mouse button,
    so spreading the pinch apart while moving drags/grabs on-screen objects.

Two hands:
  - The distance between the two index fingertips is tracked frame to
    frame. Pulling hands apart zooms in (Ctrl + scroll up), pushing them
    together zooms out (Ctrl + scroll down) - the classic "hologram" pull
    gesture.

Run with `python tools/gesture_control.py`. Move the mouse to a screen
corner at any time to trigger PyAutoGUI's fail-safe and abort.
"""

from __future__ import annotations

import argparse
import math
import sys

import cv2
import mediapipe as mp
import pyautogui

pyautogui.FAILSAFE = True
pyautogui.PAUSE = 0

INDEX_TIP = 8
THUMB_TIP = 4

WINDOW_NAME = "Gesture Control (press q to quit)"


class Smoother:
    """Exponential moving average to stop raw landmark jitter from twitching the cursor."""

    def __init__(self, alpha: float) -> None:
        self.alpha = alpha
        self._value: tuple[float, float] | None = None

    def update(self, point: tuple[float, float]) -> tuple[float, float]:
        if self._value is None:
            self._value = point
        else:
            ax, ay = self._value
            px, py = point
            self._value = (
                ax + self.alpha * (px - ax),
                ay + self.alpha * (py - ay),
            )
        return self._value


def landmark_px(landmark, frame_w: int, frame_h: int) -> tuple[float, float]:
    return landmark.x * frame_w, landmark.y * frame_h


def map_to_screen(
    point: tuple[float, float],
    frame_w: int,
    frame_h: int,
    screen_w: int,
    screen_h: int,
    margin: float,
) -> tuple[int, int]:
    """Map a point from an inset 'active region' of the frame to the full screen.

    The margin keeps the user from having to reach the physical edges of the
    camera view to hit the edges of the screen.
    """
    x0, x1 = frame_w * margin, frame_w * (1 - margin)
    y0, y1 = frame_h * margin, frame_h * (1 - margin)
    nx = (point[0] - x0) / max(x1 - x0, 1e-6)
    ny = (point[1] - y0) / max(y1 - y0, 1e-6)
    nx = min(max(nx, 0.0), 1.0)
    ny = min(max(ny, 0.0), 1.0)
    return int(nx * screen_w), int(ny * screen_h)


def distance(a: tuple[float, float], b: tuple[float, float]) -> float:
    return math.hypot(a[0] - b[0], a[1] - b[1])


def zoom(steps: int) -> None:
    pyautogui.keyDown("ctrl")
    pyautogui.scroll(steps)
    pyautogui.keyUp("ctrl")


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--camera", type=int, default=0, help="camera device index")
    parser.add_argument(
        "--sensitivity",
        type=float,
        default=0.4,
        help="cursor smoothing factor, 0-1 (higher = snappier, lower = smoother)",
    )
    parser.add_argument(
        "--pinch-threshold",
        type=float,
        default=40.0,
        help="pixel distance below which thumb+index counts as a pinch/click",
    )
    parser.add_argument(
        "--zoom-threshold",
        type=float,
        default=25.0,
        help="pixel change in two-hand spread required to trigger one zoom step",
    )
    parser.add_argument(
        "--margin",
        type=float,
        default=0.15,
        help="fraction of the frame edges treated as dead zone for cursor mapping",
    )
    parser.add_argument(
        "--no-preview",
        action="store_true",
        help="do not open the camera preview window",
    )
    return parser.parse_args(argv)


def main(argv: list[str]) -> int:
    args = parse_args(argv)

    cap = cv2.VideoCapture(args.camera)
    if not cap.isOpened():
        print(f"Could not open camera index {args.camera}", file=sys.stderr)
        return 1

    screen_w, screen_h = pyautogui.size()
    smoother = Smoother(alpha=args.sensitivity)
    pinched = False
    zoom_baseline: float | None = None

    hands = mp.solutions.hands.Hands(
        max_num_hands=2,
        min_detection_confidence=0.7,
        min_tracking_confidence=0.6,
    )
    drawer = mp.solutions.drawing_utils

    try:
        while True:
            ok, frame = cap.read()
            if not ok:
                break
            frame = cv2.flip(frame, 1)
            frame_h, frame_w = frame.shape[:2]

            rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
            result = hands.process(rgb)
            hand_landmarks = result.multi_hand_landmarks or []

            if len(hand_landmarks) == 1:
                lm = hand_landmarks[0].landmark
                index_pt = landmark_px(lm[INDEX_TIP], frame_w, frame_h)
                thumb_pt = landmark_px(lm[THUMB_TIP], frame_w, frame_h)

                smoothed = smoother.update(index_pt)
                sx, sy = map_to_screen(
                    smoothed, frame_w, frame_h, screen_w, screen_h, args.margin
                )
                pyautogui.moveTo(sx, sy)

                pinch_dist = distance(index_pt, thumb_pt)
                is_pinched = pinch_dist < args.pinch_threshold
                if is_pinched and not pinched:
                    pyautogui.mouseDown()
                elif not is_pinched and pinched:
                    pyautogui.mouseUp()
                pinched = is_pinched
                zoom_baseline = None
            else:
                if pinched:
                    pyautogui.mouseUp()
                    pinched = False

                if len(hand_landmarks) == 2:
                    tip_a = landmark_px(
                        hand_landmarks[0].landmark[INDEX_TIP], frame_w, frame_h
                    )
                    tip_b = landmark_px(
                        hand_landmarks[1].landmark[INDEX_TIP], frame_w, frame_h
                    )
                    spread = distance(tip_a, tip_b)

                    if zoom_baseline is None:
                        zoom_baseline = spread
                    else:
                        delta = spread - zoom_baseline
                        if abs(delta) >= args.zoom_threshold:
                            zoom(2 if delta > 0 else -2)
                            zoom_baseline = spread
                else:
                    zoom_baseline = None

            if not args.no_preview:
                for hl in hand_landmarks:
                    drawer.draw_landmarks(frame, hl, mp.solutions.hands.HAND_CONNECTIONS)
                cv2.imshow(WINDOW_NAME, frame)
                if cv2.waitKey(1) & 0xFF == ord("q"):
                    break
    finally:
        if pinched:
            pyautogui.mouseUp()
        hands.close()
        cap.release()
        cv2.destroyAllWindows()

    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
