#!/usr/bin/env python3
"""
Зашифровывает клиентский контент VDSLoader (AES-256-GCM) и удаляет открытые файлы.

Файлы из src/main/resources/assets/vdsloader/ (кроме icon.png) переносятся в
src/main/resources/encrypted/vdsloader/<path>.enc в формате: IV(12) || ciphertext || tag(16).

Запуск (из каталога client/):
    pip install cryptography
    python3 encrypt_assets.py

Ключ совпадает с VDSCrypto.KEY в Java (SHA-256 от "VDSLoader-encryption-key").
"""
import os
import hashlib

from cryptography.hazmat.primitives.ciphers.aead import AESGCM

KEY = hashlib.sha256(b"VDSLoader-encryption-key").digest()  # 32 байта, как в Java
A = AESGCM(KEY)

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "src", "main", "resources", "assets", "vdsloader")
DST = os.path.join(HERE, "src", "main", "resources", "encrypted", "vdsloader")
KEEP_PLAINTEXT = {"icon.png"}

count = 0
for root, dirs, files in os.walk(SRC):
    for fn in files:
        if fn in KEEP_PLAINTEXT:
            continue
        full = os.path.join(root, fn)
        rel = os.path.relpath(full, SRC).replace(os.sep, "/")
        plain = open(full, "rb").read()
        iv = os.urandom(12)
        ct = A.encrypt(iv, plain, None)  # ciphertext + tag
        out = os.path.join(DST, rel + ".enc")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        open(out, "wb").write(iv + ct)
        os.remove(full)
        count += 1
        print(f"encrypted: {rel} -> encrypted/vdsloader/{rel}.enc")

# почистим пустые каталоги
for root, dirs, files in os.walk(SRC, topdown=False):
    if not os.listdir(root):
        try:
            os.rmdir(root)
        except OSError:
            pass

print(f"\nГотово: зашифровано {count} файлов.")
