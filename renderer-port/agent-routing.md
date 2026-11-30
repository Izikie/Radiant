| Tier | Model | Effort | Tasks |
| --- | --- | --- | --- |
| Default | `gpt-6.2-sol` | Medium | Port passes that follow an established pattern, mechanical edits, docs, history and resume updates |
| Escalate | `gpt-6.2-astra` | High | A separately requested parity follow-up, new architecture, fixture design, workflow and cost analysis |

Delegate only bounded edits with a written brief. Escalate failed delegated work once and return the outcome.
The owning session handles Vulkan passes, parity diagnosis, and `check.py`. After three failed `check.py` rounds on
the same pass, report the specific differences and stop the session.
