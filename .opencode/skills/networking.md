# Networking

## TCP ports

| Port | Service | Direction |
|------|---------|-----------|
| 8081 | Joystick commands (MOT/TEL/STOP) | Phone1→Phone2→Arduino |
| 8080 | MJPEG camera stream | Phone2→Phone1 |

## TcpClient (network/TcpClient.java)
- TCP client, connects to `host:port`
- `Listener` is `volatile` — safe to set before OR after `connect()`
- Bidirectional: `send(String)` for commands, `onCommandReceived` for telemetry responses

## TcpCommandServer (network/TcpCommandServer.java)
- ServerSocket on port 8081
- Accepts multiple clients, reads lines from each in a handler thread
- `CommandListener.onCommandReceived(command, clientHandler)` — clientHandler can `send()` back
- `broadcast(String)` sends to all connected clients

## CommandBridge (network/CommandBridge.java)
- Wires `TcpCommandServer.CommandListener` → `BluetoothViewModel.send()`
- Wires `BluetoothConnectionService.ConnectionListener.onDataReceived()` → `TcpCommandServer.broadcast()`
- Only instantiated in Receptor mode
