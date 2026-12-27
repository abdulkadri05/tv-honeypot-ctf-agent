# The sandbox the agent runs its commands in. Built once:  docker build -t flaghunter:latest docker/
FROM debian:bookworm-slim

ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update && apt-get install -y --no-install-recommends \
        python3 python3-pip python3-venv \
        file binutils binwalk foremost steghide \
        xxd openssl gdb netcat-openbsd curl wget unzip p7zip-full \
        john sqlite3 libimage-exiftool-perl zbar-tools ruby \
        build-essential git strace && \
    rm -rf /var/lib/apt/lists/*
RUN pip3 install --no-cache-dir --break-system-packages \
        pwntools pycryptodome requests sympy || \
    pip3 install --no-cache-dir --break-system-packages pwntools pycryptodome requests sympy
RUN gem install --no-document zsteg || true
RUN useradd -m hunter && mkdir -p /ctf/work && chown -R hunter /ctf
USER hunter
WORKDIR /ctf/work
CMD ["sleep", "infinity"]
