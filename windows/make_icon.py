# Иконка программы для Windows (рисуется при сборке — та же, что у приложения на телефоне)
from PIL import Image, ImageDraw
S = 1024
img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
d.rounded_rectangle([0, 0, S - 1, S - 1], radius=220, fill="#2A1238")
o, k = 22, S / 64
P = lambda x, y: ((x - o) * k, (y - o) * k)
d.rounded_rectangle([*P(30, 30), *P(78, 78)], radius=4 * k, fill="#F4ECF8")
d.rounded_rectangle([*P(30, 30), *P(78, 42)], radius=4 * k, fill="#E0388F")
d.rectangle([*P(30, 38), *P(78, 42)], fill="#E0388F")
for y, w in ((49, 22), (57, 18), (65, 20)):
    d.rectangle([*P(37, y), *P(37 + w, y + 4)], fill="#9B2FD0")
d.ellipse([*P(58, 48), *P(78, 68)], fill="#5FE0C0")
d.polygon([P(67, 51), P(69, 51), P(69, 58), P(74, 58), P(74, 60), P(67, 60)], fill="#170C20")
img.save("icon.ico", sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
