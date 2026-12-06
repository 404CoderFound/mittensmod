# Configuration

The first startup creates `config/mittens.json`. On dedicated servers edit the server-side copy and restart the game or server.

| Key | Default | Effect |
| --- | --- | --- |
| `ambientEncounters` | `true` | Enables naturally timed kitten encounters in Overworld survival. Admin commands remain available. |
| `sound` | `true` | Enables encounter sounds. Minecraft's subtitle and Neutral Creatures settings also apply. |
| `darkness` | `true` | Enables a brief darkness cue during certain late encounters in low light. |
| `encounterIntervalSeconds` | `110` | Base delay between successful natural encounters. The director adds a random delay of up to 54 seconds and waits for safe placement. Set a value from 20 to 900. |

The journal resides in the Overworld's `data/mittens_journal.dat`.
