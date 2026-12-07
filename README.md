# nobot

A full robot physical simulation for FRC. MuJoCo owns the mechanical plant;
a small Python client sends motor voltages over UDP and receives state
snapshots.

## Setup

```powershell
uv sync
```

## Run

Start the simulator:

```powershell
uv run nobot
```

In another terminal, start the drive client:

```powershell
uv run nobot-client
```

The client window must have focus for key input.

| Key | Action |
|---|---|
| W / S | drive forward / backward |
| A / D | turn left / right |
| J / K | run the pinion motor in opposite directions |
| Esc | quit the client |

The pinion motor is limited to 12 V by default. Adjust it with the simulator's
`--pinion-voltage-limit` and the client's `--pinion-voltage` options.

## Model import and runtime mappings

- `config.json` is consumed by `onshape-to-robot` and contains the CAD import
  settings.
- After exporting, run `uv run python tools/apply_mjcf_overrides.py` to apply
  the solver settings in `mjcf-overrides.json` to `robot.xml`.
- `hardware-map.json` maps motor names to CAN bus/device IDs or PWM ports, and
  encoder names to DIO A/B ports and model joints. Leave unused ID fields `null`.
  The planned Java runtime will consume it; the current Python simulator does
  not yet.

Simulator viewer controls:

| Key | Action |
|---|---|
| Space | pause / resume |
| Backspace | reset the robot |

Close the simulator viewer to quit.

## Ports

| Purpose | Default |
|---|---|
| Motor commands | `udp://127.0.0.1:49500` |
| State snapshots | `udp://127.0.0.1:49501` |

Both sides accept command-line overrides:

```powershell
uv run nobot --command-port 49500 --state-port 49501
uv run nobot-client --command-port 49500 --state-port 49501
```

## Protocol

See [`bridge-protocol.md`](bridge-protocol.md) for the message fields, motor
model, and the deferred lifecycle work.

The protobuf schema is `proto/nobot.proto`. Regenerate the checked-in Python
bindings after changing it:

```powershell
uv run --group dev python -m grpc_tools.protoc -I proto `
  --python_out=src/nobot/protocol --pyi_out=src/nobot/protocol proto/nobot.proto
```
