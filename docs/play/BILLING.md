# Play Billing products — Nesthaven Pro

Create exactly these in Play Console (Monetize → Products). IDs must match
`app/src/main/java/com/singhsec/nestlog/billing/Billing.kt`.

## Subscriptions
| Product ID | Name | Base plan | Price (USD) | Offer |
|---|---|---|---|---|
| `nesthaven_pro_monthly` | Nesthaven Pro (Monthly) | `monthly`, auto-renewing, 1 month | $6.99 | none |
| `nesthaven_pro_annual` | Nesthaven Pro (Annual) | `annual`, auto-renewing, 1 year | $39.99 | Free trial 7 days (new subscribers) |

- Enable grace period (recommended 7 days) and account hold on both.
- Subscription benefits text: "Unlimited children, charts, next-nap estimates,
  growth & milestones, pediatrician PDF, watch extras. Core logging stays free."

## One-time product
| Product ID | Name | Price (USD) |
|---|---|---|
| `nesthaven_pro_lifetime` | Nesthaven Pro (Lifetime) | $79.99 |

## Notes
- App displays Play's localized prices at runtime; listing copy quotes USD.
- Entitlement = any owned Pro product returned by Play (covers grace/hold).
  Purchases are acknowledged in-app; restore re-queries Play.
- No server-side receipt validation (no server). Acceptable for a consumer
  unlock; do not add a server just for this.
- Test with license testers + Play Billing test instruments before release.

## Trial length (Play Console, post-launch test)
Ship with the 7-day annual trial. Post-launch, A/B test a 14-day trial
offer (matches Huckleberry; longer trials convert better in RevenueCat
2026 data) via a second offer on `nesthaven_pro_annual` — Console-only
change, no app update. Watch refund rate alongside conversion.
