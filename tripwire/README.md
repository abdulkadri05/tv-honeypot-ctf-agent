# Tripwire

A honeypot for an Android TV box. It runs decoy network services and shows every connection attempt live
on the TV, mapped to MITRE ATT&CK.

Defensive tool, for your own network. The decoys grant no real access — they only record what an attacker
sends.

## Services

| Service | Port | What it does |
|---|---|---|
| SSH     | 2222 | Sends an OpenSSH banner, logs the client |
| Telnet  | 2323 | Fake login prompt, logs username/password |
| FTP     | 2121 | Fake ProFTPD, logs USER/PASS |
| HTTP    | 8080 | Fake IP-camera admin page, logs login attempts |

High ports are used because binding 22/23/21 needs root, which a stock TV box doesn't give you.

## On the TV

A live feed of attempts, newest first, colour-coded by severity, with the ATT&CK technique for each. A
header shows the box's address and counters. One source hitting several services within a few seconds is
flagged as a scan. OK arms or disarms the traps, so it only listens when you want. Events are also written
to `attacks.jsonl`.

## Build and install

Open the project in Android Studio and run it, or build from the command line:

```
gradle assembleDebug
adb connect <box-ip>:5555
adb install app/build/outputs/apk/debug/app-debug.apk
```

Then launch Tripwire on the box and arm it.

## Read the log

```
adb -s <box-ip>:5555 exec-out run-as tv.tripwire cat files/attacks.jsonl
```
