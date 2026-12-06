# Working notes: decisions and what they tell me

## Decision log
| # | My recommendation | Your response | Signal |
|---|---|---|---|
| 1 | Expo React Native over PWA or native Android | Pending | - |
| 2 | Assumed rotation = portrait ring view, landscape big-digit view | Accepted ("Yes, go for it") | Accepts a concrete recommendation with one clear assumption; did not need the alternatives |
| 3 | Mockup before committing to a stack | Accepted | Wants to see the look before deciding on tech |

| 4 | Next: scaffold Expo with rotation-only screen | Did not answer; added requirements instead (voice memo notification, Pixel 10 OLED/always-on) | Thinks in terms of features and daily use on own device. Platform is Android-only, which changes recommendation 1 |

| 5 | Switch to native Android (Kotlin, Compose) since Pixel-only; add ambient and notification screens to mockup | Accepted ("Yes") | Accepts a platform change when the reasoning is tied to their own device and requirements. Pending: iOS is not wanted, voice memo = spoken clip at phase end (assumed, not explicitly confirmed) |

## Patterns so far
- Adds requirements before committing to build. Wants the product shaped first.
- Fast to confirm when the recommendation is specific and low-risk.
- Asked for visuals early, so design feel matters to you alongside platform choice.

## Check-in calibration
- Check in less on: visual direction defaults, scaffolding choices that are easy to reverse.
- Check in more on: platform choice, anything that locks the stack, what rotation should do.
