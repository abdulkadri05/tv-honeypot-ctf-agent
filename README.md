# TV box honeypot + CTF agent

Two small security projects I built on spare hardware, and a demo where one attacks the other.

I had a couple of old Android TV boxes doing nothing, so I turned one into a **honeypot** (a decoy that
detects intruders on a network) and wrote an **AI agent** that tries to break into machines on its own.
Then I pointed the agent at the honeypot: one box runs the attack, the other catches it live.

Everything here runs on a home LAN. Nothing is exposed to the internet, and the agent is meant for
Capture-The-Flag practice and lab targets, not real systems.

## 1. Tripwire — the honeypot

Lives in [`tripwire/`](tripwire/). An Android app for a TV box that opens fake services:

- a fake SSH server (sends a real-looking banner and logs what connects)
- a fake FTP server (takes USER/PASS and records the guesses)
- a fake Telnet login
- a fake IP-camera admin web page that logs every login attempt

Nobody on the network has any reason to touch these, so every connection is suspicious by definition,
which means almost no false alarms. Each hit shows up live on the TV, colour-coded by how serious it is,
and tagged with the matching [MITRE ATT&CK](https://attack.mitre.org/) technique (brute force, service
discovery, web exploitation, and so on). If one source pokes several services within a few seconds, it
flags that as a scan. Everything is also written to a log file for later analysis.

This is a **low-interaction** honeypot: the services only answer enough to look real and record the
attempt. There is no fake shell or filesystem behind them.

## 2. flaghunter — the CTF agent

Lives in [`flaghunter/`](flaghunter/). A command-line tool that tries to solve CTF challenges by itself.

A local language model (through [Ollama](https://ollama.com)) does the reasoning, and every command it
decides to run executes inside a **locked-down Docker container** — dropped capabilities, no new
privileges, memory and CPU limits, challenge files mounted read-only. So even though the model runs
whatever commands it wants, it can't touch the host.

The loop is simple: reason, run one command, read the output, repeat, until it finds a flag or gives up.
For a remote target it does a quick port scan first and feeds the open services back into the model so it
spreads its attempts around instead of fixating on one.

It uses a small 7B model, so it's a prototype: it handles easy and medium challenges and is inconsistent
on harder ones. The design is the interesting part, not the win rate.

## The demo

Point flaghunter at the Tripwire box:

```
flaghunter solve --remote <box-ip>:8080 --desc "This host exposes several network services."
```

flaghunter scans, finds the fake SSH/FTP/Telnet/HTTP services, and starts attacking them. On the TV,
Tripwire lights up in real time: a scan alert, then the brute-force attempts. One screen attacking, one
screen defending.

## Setup

Each folder has its own README with the details:

- [`tripwire/README.md`](tripwire/README.md) — build the APK and install it on an Android TV box over ADB.
- [`flaghunter/README.md`](flaghunter/README.md) — install Ollama, build the Docker sandbox, run the agent.

## What I used

Java (Android), raw TCP sockets, Python, Docker, Ollama, ADB, and the MITRE ATT&CK framework.
