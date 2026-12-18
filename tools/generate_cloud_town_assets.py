#!/usr/bin/env python3
"""
《云朵小镇 · Cloud Town》黏土绘本风 3D 微缩沙盘资产与程序化音效生成脚本（纯 Python 3 标准库）：
- 生成程序化哑光黏土质感 PNG 贴图（草地广场、烘焙接触阴影、红陶底座、米白墙面、暖色瓦顶、原木、柔和云朵）
- 生成 64 字节对齐的 USDZ 3D 模型（厚底座微缩地形盘、大轮廓地标建筑、2 款黏土居民、萤火虫、许愿小光灯、太阳/月亮、立体云与 4 套表情、雨滴/雨洼/雪/风叶/彩虹、5 件心愿装饰、干净天穹与星点）
- 生成 10 个零版权 16-bit PCM WAV 音效至 app/src/main/assets/audio/（含 4 轨独立环境混音与专注完成提示音）
"""

import math
import os
import struct
import wave
import zipfile
import zlib

ROOT_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS_DIR = os.path.join(ROOT_DIR, "app", "src", "main", "assets")
AUDIO_DIR = os.path.join(ASSETS_DIR, "audio")
BUILD_DIR = os.path.join(ROOT_DIR, "tools", "_build_usdz")


def lerp(a: float, b: float, t: float) -> float:
    t_c = max(0.0, min(1.0, t))
    return a + (b - a) * t_c


def clamp_byte(v: float) -> int:
    return int(max(0.0, min(255.0, v)))


def hash2d(u: float, v: float, seed: float = 1.0) -> float:
    n = math.sin(u * 127.1 + v * 311.7 + seed * 74.7) * 43758.5453123
    return n - math.floor(n)


def value_noise(u: float, v: float, freq: float, seed: float = 1.0) -> float:
    x = u * freq
    y = v * freq
    ix = math.floor(x)
    iy = math.floor(y)
    fx = x - ix
    fy = y - iy
    sx = fx * fx * (3.0 - 2.0 * fx)
    sy = fy * fy * (3.0 - 2.0 * fy)
    n00 = hash2d(ix, iy, seed)
    n10 = hash2d(ix + 1, iy, seed)
    n01 = hash2d(ix, iy + 1, seed)
    n11 = hash2d(ix + 1, iy + 1, seed)
    return lerp(lerp(n00, n10, sx), lerp(n01, n11, sx), sy)


def fbm_noise(u: float, v: float, base_freq: float = 6.0, seed: float = 1.0) -> float:
    val = 0.0
    amp = 0.55
    freq = base_freq
    for k in range(3):
        val += value_noise(u, v, freq, seed + k * 13.7) * amp
        freq *= 2.05
        amp *= 0.45
    return val


# ---------------------------------------------------------------------------
# 1. 纯 Python PNG 编码与黏土绘本风程序化贴图
# ---------------------------------------------------------------------------
def write_png_rgba(path: str, width: int, height: int, rgba_bytes: bytes) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    raw_rows = bytearray()
    stride = width * 4
    for y in range(height):
        raw_rows.append(0)
        start = y * stride
        raw_rows.extend(rgba_bytes[start : start + stride])

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw_rows), level=6)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n")
        f.write(chunk(b"IHDR", ihdr))
        f.write(chunk(b"IDAT", idat))
        f.write(chunk(b"IEND", b""))


def dist_point_to_seg(px: float, pz: float, ax: float, az: float, bx: float, bz: float) -> float:
    vx, vz = bx - ax, bz - az
    wx, wz = px - ax, pz - az
    c1 = vx * wx + vz * wz
    if c1 <= 0.0:
        return math.hypot(px - ax, pz - az)
    c2 = vx * vx + vz * vz
    if c2 <= c1:
        return math.hypot(px - bx, pz - bz)
    t = c1 / c2
    return math.hypot(px - (ax + t * vx), pz - (az + t * vz))


def generate_clay_meadow_texture(path: str, size: int = 512) -> None:
    """
    生成黏土绘本风 3 分区岛面贴图（512px）：
    - 前景开阔暖米砂广场 + 中景池塘周边步道 + 后景鼠尾草草地
    - 与地标新坐标严格对齐的投影与接触阴影，增强地面与建筑对比度
    """
    R = 0.54
    buf = bytearray(size * size * 4)
    # 投影与接触阴影中心（匹配 Step 6 坐标：更大建筑、池塘与石板路径）
    shadow_spots = [
        (-0.205, -0.170, 0.145, 0.42),  # left bakery
        (0.000, -0.275, 0.165, 0.44),   # center tall cottage
        (0.200, -0.180, 0.140, 0.40),   # right studio cottage
        (-0.400, -0.090, 0.125, 0.42),  # back-left tree
        (0.400, -0.090, 0.105, 0.38),   # back-right windmill
        (0.000, 0.020, 0.160, 0.26),    # midground pond basin rim
        (-0.270, 0.200, 0.048, 0.28),   # left streetlamp
        (0.270, 0.200, 0.048, 0.28),    # right streetlamp
    ]
    path_segs = [
        ((-0.20, -0.10), (-0.19, 0.21), 0.036),  # bakery path to left plaza
        ((0.20, -0.10), (0.19, 0.21), 0.034),    # studio path to right plaza
        ((-0.34, -0.04), (-0.23, 0.22), 0.032),  # tree path
        ((0.34, -0.04), (0.23, 0.22), 0.032),    # windmill path
        ((0.00, 0.11), (0.00, 0.27), 0.048),     # pond front apron to plaza
        ((-0.34, 0.26), (-0.22, 0.28), 0.028),   # left meadow stepping spur
        ((0.34, 0.25), (0.22, 0.28), 0.028),     # right meadow stepping spur
    ]
    stepping_stones = [
        (-0.32, 0.24), (-0.27, 0.26), (0.31, 0.23), (0.26, 0.26),
        (-0.14, 0.15), (0.14, 0.15), (-0.06, 0.16), (0.06, 0.16),
    ]

    for py in range(size):
        st_v = 1.0 - (py / (size - 1))  # USD v=1 对应 PNG 顶部 y=0
        z = (st_v - 0.5) * 2.0 * R
        for px in range(size):
            st_u = px / (size - 1)
            x = (st_u - 0.5) * 2.0 * R

            clay_grain = (fbm_noise(st_u, st_v, 12.0, 1.3) - 0.5) * 22.0
            clover_patch = (fbm_noise(st_u, st_v, 4.2, 7.3) - 0.5) * 54.0
            sculpt_wave = math.sin(x * 16.0 + z * 11.0) * 6.0

            # 深浅两色草地生态斑块 + 柔和绘本肌理，彻底消除纯色大绿饼感
            r = 104.0 + clay_grain * 1.2 + clover_patch * 0.72 + sculpt_wave * 0.8
            g = 152.0 + clay_grain * 1.2 + clover_patch * 1.08 + sculpt_wave * 1.1
            b = 78.0 + clay_grain * 0.8 + clover_patch * 0.48 + sculpt_wave * 0.5

            # 前景开阔亮暖砂广场（带明确石质路缘边界，消除大绿饼感）
            plaza_d = math.hypot((x - 0.0) / 0.31, (z - 0.275) / 0.132)
            plaza_mask = max(0.0, min(1.0, (0.94 - plaza_d) / 0.10))
            kerb_mask = max(0.0, min(1.0, 1.0 - abs(plaza_d - 0.97) / 0.07))
            # 延伸前景石板小径直达前端草坡，增加前景纵深与层次
            apron_d = dist_point_to_seg(x, z, 0.0, 0.34, 0.0, 0.50)
            apron_mask = max(0.0, min(1.0, (0.068 - apron_d) / 0.014))
            path_mask = max(0.0, apron_mask * 0.90)
            for (ax, az), (bx, bz), pw in path_segs:
                d = dist_point_to_seg(x, z, ax, az, bx, bz)
                m = max(0.0, min(1.0, (pw - d) / 0.014))
                path_mask = max(path_mask, m)
            pave = max(plaza_mask, path_mask * 0.88)
            stone_var = (fbm_noise(st_u, st_v, 24.0, 4.1) - 0.5) * 16.0
            if pave > 0.01:
                plaza_ring = 1.0 - max(0.0, min(1.0, abs(plaza_d - 0.78) / 0.08)) * 0.09
                pr = (236.0 + stone_var) * plaza_ring
                pg = (220.0 + stone_var * 0.9) * plaza_ring
                pb = (186.0 + stone_var * 0.75) * plaza_ring
                r = lerp(r, pr, pave)
                g = lerp(g, pg, pave)
                b = lerp(b, pb, pave)
            if kerb_mask > 0.01:
                kr = 194.0 + stone_var * 0.7
                kg = 176.0 + stone_var * 0.6
                kb = 144.0 + stone_var * 0.5
                r = lerp(r, kr, kerb_mask * 0.92)
                g = lerp(g, kg, kerb_mask * 0.92)
                b = lerp(b, kb, kerb_mask * 0.92)

            # 散落暖灰圆润汀步石点缀前景草坡路径
            for sx, sz in stepping_stones:
                sd = math.hypot(x - sx, z - sz)
                if sd < 0.022:
                    sm = max(0.0, min(1.0, (0.022 - sd) / 0.006))
                    r = lerp(r, 212.0 + stone_var * 0.6, sm * 0.90)
                    g = lerp(g, 198.0 + stone_var * 0.5, sm * 0.90)
                    b = lerp(b, 170.0 + stone_var * 0.4, sm * 0.90)

            # 外缘垂边倒角压暗（清晰区分顶面与苔藓边沿）
            rad = math.hypot(x, z) / R
            edge_ao = max(0.0, rad - 0.80) * 92.0
            r -= edge_ao * 0.70
            g -= edge_ao * 0.60
            b -= edge_ao * 0.48

            # 建筑与地标底部接触阴影
            shadow = 0.0
            for sx, sz, sr, strength in shadow_spots:
                d = math.hypot(x - sx, z - sz)
                if d < sr:
                    shadow = max(shadow, strength * ((1.0 - d / sr) ** 1.45))
            mul = 1.0 - shadow

            idx = (py * size + px) * 4
            buf[idx] = clamp_byte(r * mul)
            buf[idx + 1] = clamp_byte(g * mul)
            buf[idx + 2] = clamp_byte(b * mul)
            buf[idx + 3] = 255
    write_png_rgba(path, size, size, bytes(buf))


def generate_clay_clay_surface(path: str, base_rgb, grain_amp: float = 14.0, ao_bottom: float = 0.25, bands: bool = False, seed: float = 2.0, size: int = 128) -> None:
    """生成高糙度手工黏土/陶土/木纹质感贴图，底缘（v->0，PNG 底部）带柔和接触压暗。"""
    buf = bytearray(size * size * 4)
    for py in range(size):
        v_top_to_bot = py / (size - 1)  # 0=top, 1=bottom
        for px in range(size):
            u = px / (size - 1)
            n = (fbm_noise(u, v_top_to_bot, 10.0, seed) - 0.5) * grain_amp
            band = math.sin(v_top_to_bot * 22.0 + u * 3.0) * 6.0 if bands else 0.0
            ao = 1.0 - ao_bottom * (v_top_to_bot ** 1.8)
            r = (base_rgb[0] + n + band) * ao
            g = (base_rgb[1] + n * 0.9 + band * 0.85) * ao
            b = (base_rgb[2] + n * 0.8 + band * 0.7) * ao
            idx = (py * size + px) * 4
            buf[idx] = clamp_byte(r)
            buf[idx + 1] = clamp_byte(g)
            buf[idx + 2] = clamp_byte(b)
            buf[idx + 3] = 255
    write_png_rgba(path, size, size, bytes(buf))


def generate_backdrop_texture(path: str, width: int = 512, height: int = 256) -> None:
    """生成干净柔和的低饱和暖调绘本天空渐变。"""
    buf = bytearray(width * height * 4)
    for y in range(height):
        v = y / (height - 1)
        top = (198, 220, 240)
        mid = (228, 236, 244)
        bot = (204, 214, 228)
        if v < 0.55:
            t = v / 0.55
            c = (lerp(top[0], mid[0], t), lerp(top[1], mid[1], t), lerp(top[2], mid[2], t))
        else:
            t = (v - 0.55) / 0.45
            c = (lerp(mid[0], bot[0], t), lerp(mid[1], bot[1], t), lerp(mid[2], bot[2], t))
        for x in range(width):
            idx = (y * width + x) * 4
            buf[idx] = int(c[0])
            buf[idx + 1] = int(c[1])
            buf[idx + 2] = int(c[2])
            buf[idx + 3] = 255
    write_png_rgba(path, width, height, bytes(buf))


# ---------------------------------------------------------------------------
# 2. 通用网格构建与 USDZ 打包工具
# ---------------------------------------------------------------------------
class MeshPart:
    def __init__(self, name: str, material: str, double_sided: bool = False, origin=None):
        self.name = name
        self.material = material
        self.double_sided = double_sided
        self.origin = origin
        self.pts = []
        self.nrms = []
        self.uvs = []
        self.cnt = []
        self.idx = []

    def add_triangle(self, p0, p1, p2, n0=None, n1=None, n2=None, uv0=(0.5, 0.5), uv1=(0.5, 0.5), uv2=(0.5, 0.5)):
        if n0 is None or n1 is None or n2 is None:
            ux, uy, uz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
            vx, vy, vz = p2[0] - p0[0], p2[1] - p0[1], p2[2] - p0[2]
            nx = uy * vz - uz * vy
            ny = uz * vx - ux * vz
            nz = ux * vy - uy * vx
            l = math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-8
            n = (nx / l, ny / l, nz / l)
            n0 = n1 = n2 = n
        base = len(self.pts)
        self.pts.extend([p0, p1, p2])
        self.nrms.extend([n0, n1, n2])
        self.uvs.extend([uv0, uv1, uv2])
        self.cnt.append(3)
        self.idx.extend([base, base + 1, base + 2])

    def add_quad(self, p0, p1, p2, p3, smooth_n=None, uv0=(0.0, 0.0), uv1=(1.0, 0.0), uv2=(1.0, 1.0), uv3=(0.0, 1.0)):
        if smooth_n is not None:
            self.add_triangle(p0, p1, p2, smooth_n[0], smooth_n[1], smooth_n[2], uv0, uv1, uv2)
            self.add_triangle(p0, p2, p3, smooth_n[0], smooth_n[2], smooth_n[3], uv0, uv2, uv3)
        else:
            self.add_triangle(p0, p1, p2, uv0=uv0, uv1=uv1, uv2=uv2)
            self.add_triangle(p0, p2, p3, uv0=uv0, uv1=uv2, uv2=uv3)


def transform_pt(pt, offset=(0.0, 0.0, 0.0), yaw_deg=0.0, pitch_deg=0.0, roll_deg=0.0):
    x, y, z = pt
    if roll_deg != 0.0:
        r = math.radians(roll_deg)
        c, s = math.cos(r), math.sin(r)
        x, y = x * c - y * s, x * s + y * c
    if pitch_deg != 0.0:
        r = math.radians(pitch_deg)
        c, s = math.cos(r), math.sin(r)
        y, z = y * c - z * s, y * s + z * c
    if yaw_deg != 0.0:
        r = math.radians(yaw_deg)
        c, s = math.cos(r), math.sin(r)
        x, z = x * c + z * s, -x * s + z * c
    return (x + offset[0], y + offset[1], z + offset[2])


def rotate_vec(v, yaw_deg=0.0, pitch_deg=0.0, roll_deg=0.0):
    return transform_pt(v, (0.0, 0.0, 0.0), yaw_deg, pitch_deg, roll_deg)


def add_sphere(mesh: MeshPart, center, rx, ry=None, rz=None, stacks=14, slices=20, inward=False):
    if ry is None:
        ry = rx
    if rz is None:
        rz = rx
    cx, cy, cz = center
    grid, n_grid, uv_grid = [], [], []
    for i in range(stacks + 1):
        v = i / stacks
        phi = v * math.pi
        ny = math.cos(phi)
        r_sin = math.sin(phi)
        row, nrow, urow = [], [], []
        for j in range(slices + 1):
            u = j / slices
            theta = u * math.tau
            nx = r_sin * math.cos(theta)
            nz = r_sin * math.sin(theta)
            px = cx + rx * nx
            py = cy + ry * ny
            pz = cz + rz * nz
            lnx, lny, lnz = nx / max(rx, 1e-5), ny / max(ry, 1e-5), nz / max(rz, 1e-5)
            l = math.sqrt(lnx * lnx + lny * lny + lnz * lnz) + 1e-8
            if inward:
                lnx, lny, lnz = -lnx, -lny, -lnz
            row.append((px, py, pz))
            nrow.append((lnx / l, lny / l, lnz / l))
            urow.append((u, 1.0 - v))
        grid.append(row)
        n_grid.append(nrow)
        uv_grid.append(urow)
    for i in range(stacks):
        for j in range(slices):
            p0, p1 = grid[i][j], grid[i][j + 1]
            p2, p3 = grid[i + 1][j + 1], grid[i + 1][j]
            n0, n1 = n_grid[i][j], n_grid[i][j + 1]
            n2, n3 = n_grid[i + 1][j + 1], n_grid[i + 1][j]
            u0, u1 = uv_grid[i][j], uv_grid[i][j + 1]
            u2, u3 = uv_grid[i + 1][j + 1], uv_grid[i + 1][j]
            if inward:
                mesh.add_quad(p0, p3, p2, p1, (n0, n3, n2, n1), u0, u3, u2, u1)
            else:
                mesh.add_quad(p0, p1, p2, p3, (n0, n1, n2, n3), u0, u1, u2, u3)


def add_box(mesh: MeshPart, center, sx, sy, sz, yaw_deg=0.0, pitch_deg=0.0, roll_deg=0.0):
    hx, hy, hz = sx * 0.5, sy * 0.5, sz * 0.5
    corners = [
        (-hx, -hy, hz), (hx, -hy, hz), (hx, hy, hz), (-hx, hy, hz),
        (hx, -hy, -hz), (-hx, -hy, -hz), (-hx, hy, -hz), (hx, hy, -hz),
    ]
    t = [transform_pt(c, center, yaw_deg, pitch_deg, roll_deg) for c in corners]
    faces = [
        (0, 1, 2, 3),
        (4, 5, 6, 7),
        (1, 4, 7, 2),
        (5, 0, 3, 6),
        (3, 2, 7, 6),
        (5, 4, 1, 0),
    ]
    for a, b, c, d in faces:
        mesh.add_quad(t[a], t[b], t[c], t[d])


def add_cylinder(mesh: MeshPart, base_center, r_bottom, r_top, height, segs=18, yaw_deg=0.0, pitch_deg=0.0, roll_deg=0.0, cap_top=True, cap_bottom=True):
    top_pts, bot_pts, top_uvs, bot_uvs = [], [], [], []
    for j in range(segs + 1):
        u = j / segs
        th = u * math.tau
        ct, st = math.cos(th), math.sin(th)
        bp = transform_pt((r_bottom * ct, 0.0, r_bottom * st), base_center, yaw_deg, pitch_deg, roll_deg)
        tp = transform_pt((r_top * ct, height, r_top * st), base_center, yaw_deg, pitch_deg, roll_deg)
        bot_pts.append(bp)
        top_pts.append(tp)
        bot_uvs.append((u, 0.0))
        top_uvs.append((u, 1.0))
    for j in range(segs):
        mesh.add_quad(bot_pts[j], bot_pts[j + 1], top_pts[j + 1], top_pts[j], uv0=bot_uvs[j], uv1=bot_uvs[j + 1], uv2=top_uvs[j + 1], uv3=top_uvs[j])
    if cap_top and r_top > 1e-5:
        tc = transform_pt((0.0, height, 0.0), base_center, yaw_deg, pitch_deg, roll_deg)
        tn = rotate_vec((0.0, 1.0, 0.0), yaw_deg, pitch_deg, roll_deg)
        for j in range(segs):
            mesh.add_triangle(tc, top_pts[j + 1], top_pts[j], tn, tn, tn, uv0=(0.5, 0.8), uv1=(0.7, 0.8), uv2=(0.3, 0.8))
    if cap_bottom and r_bottom > 1e-5:
        bc = transform_pt((0.0, 0.0, 0.0), base_center, yaw_deg, pitch_deg, roll_deg)
        bn = rotate_vec((0.0, -1.0, 0.0), yaw_deg, pitch_deg, roll_deg)
        for j in range(segs):
            mesh.add_triangle(bc, bot_pts[j], bot_pts[j + 1], bn, bn, bn, uv0=(0.5, 0.2), uv1=(0.3, 0.2), uv2=(0.7, 0.2))


def add_pitched_roof(mesh: MeshPart, base_center, width, length, height, yaw_deg=0.0):
    hw, hl = width * 0.5, length * 0.5
    p_fl = transform_pt((-hw, 0.0, hl), base_center, yaw_deg)
    p_fr = transform_pt((hw, 0.0, hl), base_center, yaw_deg)
    p_br = transform_pt((hw, 0.0, -hl), base_center, yaw_deg)
    p_bl = transform_pt((-hw, 0.0, -hl), base_center, yaw_deg)
    ridge_f = transform_pt((0.0, height, hl * 0.86), base_center, yaw_deg)
    ridge_b = transform_pt((0.0, height, -hl * 0.86), base_center, yaw_deg)
    mesh.add_quad(p_fl, ridge_f, ridge_b, p_bl, uv0=(0.0, 0.0), uv1=(0.0, 1.0), uv2=(1.0, 1.0), uv3=(1.0, 0.0))
    mesh.add_quad(p_br, ridge_b, ridge_f, p_fr, uv0=(0.0, 0.0), uv1=(0.0, 1.0), uv2=(1.0, 1.0), uv3=(1.0, 0.0))
    mesh.add_triangle(p_fl, p_fr, ridge_f, uv0=(0.0, 0.0), uv1=(1.0, 0.0), uv2=(0.5, 1.0))
    mesh.add_triangle(p_br, p_bl, ridge_b, uv0=(0.0, 0.0), uv1=(1.0, 0.0), uv2=(0.5, 1.0))
    mesh.add_quad(p_bl, p_br, p_fr, p_fl)


def add_ring(mesh: MeshPart, center, r_in, r_out, thickness=0.004, segs=32, pitch_deg=0.0, yaw_deg=0.0):
    for j in range(segs):
        a0 = (j / segs) * math.tau
        a1 = ((j + 1) / segs) * math.tau
        c0, s0 = math.cos(a0), math.sin(a0)
        c1, s1 = math.cos(a1), math.sin(a1)
        p0 = transform_pt((r_in * c0, thickness, r_in * s0), center, yaw_deg, pitch_deg)
        p1 = transform_pt((r_out * c0, thickness, r_out * s0), center, yaw_deg, pitch_deg)
        p2 = transform_pt((r_out * c1, thickness, r_out * s1), center, yaw_deg, pitch_deg)
        p3 = transform_pt((r_in * c1, thickness, r_in * s1), center, yaw_deg, pitch_deg)
        mesh.add_quad(p0, p1, p2, p3)


def add_arch_ribbon(mesh: MeshPart, center, radius, width, thickness, arc_deg=180.0, segs=24, yaw_deg=0.0):
    half_w = width * 0.5
    start_ang = (180.0 - arc_deg) * 0.5
    for j in range(segs):
        a0 = math.radians(start_ang + (j / segs) * arc_deg)
        a1 = math.radians(start_ang + ((j + 1) / segs) * arc_deg)
        r_i = radius - thickness * 0.5
        r_o = radius + thickness * 0.5
        o0f = transform_pt((r_o * math.cos(a0), r_o * math.sin(a0), half_w), center, yaw_deg)
        o1f = transform_pt((r_o * math.cos(a1), r_o * math.sin(a1), half_w), center, yaw_deg)
        o1b = transform_pt((r_o * math.cos(a1), r_o * math.sin(a1), -half_w), center, yaw_deg)
        o0b = transform_pt((r_o * math.cos(a0), r_o * math.sin(a0), -half_w), center, yaw_deg)
        i0f = transform_pt((r_i * math.cos(a0), r_i * math.sin(a0), half_w), center, yaw_deg)
        i1f = transform_pt((r_i * math.cos(a1), r_i * math.sin(a1), half_w), center, yaw_deg)
        i1b = transform_pt((r_i * math.cos(a1), r_i * math.sin(a1), -half_w), center, yaw_deg)
        i0b = transform_pt((r_i * math.cos(a0), r_i * math.sin(a0), -half_w), center, yaw_deg)
        mesh.add_quad(o0f, o1f, o1b, o0b)
        mesh.add_quad(i0b, i1b, i1f, i0f)
        mesh.add_quad(i0f, i1f, o1f, o0f)
        mesh.add_quad(o0b, o1b, i1b, i0b)


def add_smooth_arc(mesh: MeshPart, center, rx, ry, thickness, start_deg, end_deg, depth=0.009, segs=14):
    cx, cy, cz = center
    hz = depth * 0.5
    ht = thickness * 0.5
    rings = []
    for i in range(segs + 1):
        t = i / segs
        ang = math.radians(start_deg + (end_deg - start_deg) * t)
        ca, sa = math.cos(ang), math.sin(ang)
        nx, ny = ry * ca, rx * sa
        nl = math.hypot(nx, ny) + 1e-8
        ux, uy = nx / nl, ny / nl
        px, py = cx + rx * ca, cy + ry * sa
        ix, iy = px - ux * ht, py - uy * ht
        ox, oy = px + ux * ht, py + uy * ht
        rings.append(((ix, iy, cz + hz), (ox, oy, cz + hz), (ox, oy, cz - hz), (ix, iy, cz - hz)))
    for i in range(segs):
        a0, a1, a2, a3 = rings[i]
        b0, b1, b2, b3 = rings[i + 1]
        mesh.add_quad(a0, a1, b1, b0)
        mesh.add_quad(a3, b3, b2, a2)
        mesh.add_quad(a1, a2, b2, b1)
        mesh.add_quad(a3, a0, b0, b3)
    s0, s1, s2, s3 = rings[0]
    e0, e1, e2, e3 = rings[-1]
    mesh.add_quad(s0, s3, s2, s1)
    mesh.add_quad(e0, e1, e2, e3)


def write_usdz_from_parts(usdz_name: str, root_name: str, parts: list[MeshPart], materials: dict, extra_files=None):
    os.makedirs(BUILD_DIR, exist_ok=True)
    os.makedirs(ASSETS_DIR, exist_ok=True)

    mesh_blocks = []
    for part in parts:
        pts_s = ", ".join(f"({p[0]:.5f}, {p[1]:.5f}, {p[2]:.5f})" for p in part.pts)
        nrm_s = ", ".join(f"({n[0]:.4f}, {n[1]:.4f}, {n[2]:.4f})" for n in part.nrms)
        uv_s = ", ".join(f"({u[0]:.4f}, {u[1]:.4f})" for u in part.uvs)
        cnt_s = ", ".join(str(c) for c in part.cnt)
        idx_s = ", ".join(str(i) for i in part.idx)
        ds_line = "        uniform bool doubleSided = 1\n" if part.double_sided else ""
        origin = getattr(part, "origin", None)
        xform_lines = ""
        if origin is not None:
            xform_lines = (
                f"        double3 xformOp:translate = ({origin[0]:.5f}, {origin[1]:.5f}, {origin[2]:.5f})\n"
                f'        uniform token[] xformOpOrder = ["xformOp:translate"]\n'
            )
        mesh_blocks.append(f"""    def Mesh "{part.name}" (
        prepend apiSchemas = ["MaterialBindingAPI"]
    )
    {{
{ds_line}{xform_lines}        uniform token subdivisionScheme = "none"
        int[] faceVertexCounts = [{cnt_s}]
        int[] faceVertexIndices = [{idx_s}]
        point3f[] points = [{pts_s}]
        normal3f[] normals = [{nrm_s}] (
            interpolation = "vertex"
        )
        texCoord2f[] primvars:st = [{uv_s}] (
            interpolation = "vertex"
        )
        rel material:binding = </{root_name}/Looks/{part.material}>
    }}""")

    mat_blocks = []
    for mat_name, spec in materials.items():
        diff = spec.get("diffuse", (0.9, 0.9, 0.9))
        emis = spec.get("emissive", (0.0, 0.0, 0.0))
        rough = spec.get("roughness", 0.88)
        metal = spec.get("metallic", 0.0)
        opacity = spec.get("opacity", 1.0)
        tex_file = spec.get("texture")

        if tex_file:
            diff_line = f'                color3f inputs:diffuseColor.connect = </{root_name}/Looks/{mat_name}/DiffTex.outputs:rgb>'
            tex_shader = f"""
            def Shader "UVReader"
            {{
                uniform token info:id = "UsdPrimvarReader_float2"
                string inputs:varname = "st"
                float2 outputs:result
            }}

            def Shader "DiffTex"
            {{
                uniform token info:id = "UsdUVTexture"
                asset inputs:file = @{tex_file}@
                float2 inputs:st.connect = </{root_name}/Looks/{mat_name}/UVReader.outputs:result>
                token inputs:wrapS = "clamp"
                token inputs:wrapT = "clamp"
                float3 outputs:rgb
            }}"""
        else:
            diff_line = f"                color3f inputs:diffuseColor = ({diff[0]:.4f}, {diff[1]:.4f}, {diff[2]:.4f})"
            tex_shader = ""

        op_line = f"\n                float inputs:opacity = {opacity:.3f}" if opacity < 0.999 else ""
        mat_blocks.append(f"""        def Material "{mat_name}"
        {{
            token outputs:surface.connect = </{root_name}/Looks/{mat_name}/PreviewSurface.outputs:surface>

            def Shader "PreviewSurface"
            {{
                uniform token info:id = "UsdPreviewSurface"
{diff_line}
                color3f inputs:emissiveColor = ({emis[0]:.4f}, {emis[1]:.4f}, {emis[2]:.4f})
                float inputs:roughness = {rough:.3f}
                float inputs:metallic = {metal:.3f}{op_line}
                token outputs:surface
            }}{tex_shader}
        }}""")

    usda_text = f"""#usda 1.0
(
    defaultPrim = "{root_name}"
    metersPerUnit = 1.0
    upAxis = "Y"
)

def Xform "{root_name}"
{{
{chr(10).join(mesh_blocks)}

    def Scope "Looks"
    {{
{chr(10).join(mat_blocks)}
    }}
}}
"""
    base = usdz_name.replace(".usdz", "")
    usda_path = os.path.join(BUILD_DIR, f"{base}.usda")
    with open(usda_path, "w", encoding="utf-8", newline="\n") as f:
        f.write(usda_text)

    files = [(usda_path, f"{base}.usda")]
    if extra_files:
        files.extend(extra_files)
    pack_usdz_64_aligned(os.path.join(ASSETS_DIR, usdz_name), files)


def pack_usdz_64_aligned(usdz_path: str, files: list[tuple[str, str]]) -> None:
    with zipfile.ZipFile(usdz_path, "w", compression=zipfile.ZIP_STORED) as zf:
        for src_path, arcname in files:
            with open(src_path, "rb") as f:
                data = f.read()
            current_offset = zf.fp.tell()
            name_bytes = arcname.encode("utf-8")
            base_header_len = 30 + len(name_bytes)
            rem = (current_offset + base_header_len) % 64
            pad_len = (64 - rem) % 64
            if 0 < pad_len < 4:
                pad_len += 64
            extra = struct.pack("<HH", 0x1986, pad_len - 4) + (b"\x00" * (pad_len - 4)) if pad_len > 0 else b""
            zinfo = zipfile.ZipInfo(filename=arcname)
            zinfo.compress_type = zipfile.ZIP_STORED
            zinfo.extra = extra
            zf.writestr(zinfo, data)


# ---------------------------------------------------------------------------
# 3. 具体黏土绘本风 3D 模型生成
# ---------------------------------------------------------------------------
def meadow_height(x: float, z: float, r_frac: float) -> float:
    """草坪与后景台地起伏：前景开阔平缓、后景台地微抬，拉出前景广场/中景池塘/后景建筑纵深。"""
    dome = 0.018 * (1.0 - r_frac * r_frac)
    back_rise = 0.028 * max(0.0, min(1.0, (-z - 0.06) / 0.24))
    return dome + back_rise


def build_shared_textures():
    tex = {
        "meadow": os.path.join(BUILD_DIR, "clay_meadow.png"),
        "soil": os.path.join(BUILD_DIR, "clay_soil.png"),
        "terra": os.path.join(BUILD_DIR, "clay_terracotta.png"),
        "plinth_wood": os.path.join(BUILD_DIR, "clay_plinth_wood.png"),
        "wall": os.path.join(BUILD_DIR, "clay_wall.png"),
        "coral": os.path.join(BUILD_DIR, "clay_roof_coral.png"),
        "ochre": os.path.join(BUILD_DIR, "clay_roof_ochre.png"),
        "slate": os.path.join(BUILD_DIR, "clay_roof_slate.png"),
        "wood": os.path.join(BUILD_DIR, "clay_wood.png"),
        "cloud": os.path.join(BUILD_DIR, "clay_cloud.png"),
    }
    generate_clay_meadow_texture(tex["meadow"], size=512)
    generate_clay_clay_surface(tex["soil"], (174, 122, 82), grain_amp=16.0, ao_bottom=0.26, bands=True, seed=2.4)
    generate_clay_clay_surface(tex["terra"], (118, 72, 46), grain_amp=16.0, ao_bottom=0.28, bands=True, seed=3.1)
    generate_clay_clay_surface(tex["plinth_wood"], (44, 24, 16), grain_amp=14.0, ao_bottom=0.24, bands=True, seed=3.7)
    generate_clay_clay_surface(tex["wall"], (242, 232, 215), grain_amp=11.0, ao_bottom=0.16, bands=False, seed=4.2)
    generate_clay_clay_surface(tex["coral"], (206, 94, 78), grain_amp=14.0, ao_bottom=0.14, bands=True, seed=5.3)
    generate_clay_clay_surface(tex["ochre"], (166, 106, 54), grain_amp=14.0, ao_bottom=0.14, bands=True, seed=6.4)
    generate_clay_clay_surface(tex["slate"], (96, 132, 168), grain_amp=13.0, ao_bottom=0.15, bands=True, seed=7.5)
    generate_clay_clay_surface(tex["wood"], (136, 98, 70), grain_amp=16.0, ao_bottom=0.18, bands=True, seed=8.6)
    generate_clay_clay_surface(tex["cloud"], (248, 245, 240), grain_amp=8.0, ao_bottom=0.12, bands=False, seed=9.7)
    return tex


def build_backdrop_and_celestial(tex):
    # 远景漂浮软云（MR 透视高空点缀，绝不遮挡真实房间透视）
    dc = MeshPart("DistantCloudMesh", "DistCloudMat")
    for c, rx, ry, rz in [
        ((0.0, 0.0, 0.0), 0.34, 0.14, 0.16),
        ((-0.24, -0.04, 0.02), 0.22, 0.10, 0.14),
        ((0.24, -0.04, 0.02), 0.22, 0.10, 0.14),
    ]:
        add_sphere(dc, c, rx, ry, rz, stacks=7, slices=10)
    write_usdz_from_parts(
        "distant_cloud.usdz",
        "DistantCloud",
        [dc],
        {"DistCloudMat": {"diffuse": (0.96, 0.95, 0.98), "emissive": (0.28, 0.28, 0.32), "roughness": 0.92, "opacity": 0.72}},
    )

    # 温暖哑光金黄太阳球（约房屋总高45%、云宽30%）+ 1.6 倍直径 25% 透明柔光晕
    sun = MeshPart("SunCore", "SunMat")
    halo = MeshPart("SunHalo", "HaloMat")
    add_sphere(sun, (0.0, 0.0, 0.0), 0.040, stacks=18, slices=24)
    add_sphere(halo, (0.0, 0.0, -0.022), 0.064, 0.064, 0.008, stacks=14, slices=24)
    write_usdz_from_parts(
        "sun_orb.usdz",
        "SunOrb",
        [sun, halo],
        {
            "SunMat": {"diffuse": (1.0, 0.78, 0.20), "emissive": (0.98, 0.68, 0.12), "roughness": 0.96},
            "HaloMat": {"diffuse": (1.0, 0.85, 0.30), "emissive": (0.96, 0.74, 0.16), "roughness": 1.0, "opacity": 0.25},
        },
    )

    # 淡金暖月 + 柔和微光晕
    moon = MeshPart("MoonSphere", "MoonMat")
    moon_halo = MeshPart("MoonHalo", "MoonHaloMat")
    add_sphere(moon, (0.0, 0.0, 0.0), 0.036, stacks=18, slices=24)
    add_sphere(moon_halo, (0.0, 0.0, -0.020), 0.056, 0.056, 0.008, stacks=14, slices=24)
    write_usdz_from_parts(
        "moon.usdz",
        "MoonModel",
        [moon, moon_halo],
        {
            "MoonMat": {"diffuse": (0.99, 0.93, 0.72), "emissive": (0.86, 0.78, 0.48), "roughness": 0.65},
            "MoonHaloMat": {"diffuse": (0.98, 0.90, 0.64), "emissive": (0.80, 0.70, 0.42), "roughness": 1.0, "opacity": 0.22},
        },
    )

    star = MeshPart("StarPoly", "StarMat")
    add_sphere(star, (0.0, 0.0, 0.0), 0.035, stacks=5, slices=6)
    write_usdz_from_parts(
        "star_dot.usdz",
        "StarDot",
        [star],
        {"StarMat": {"diffuse": (1.0, 0.97, 0.84), "emissive": (0.95, 0.92, 0.70), "roughness": 0.3}},
    )


def build_island_base(tex):
    grass = MeshPart("IslandGrass", "GrassMat")
    soil = MeshPart("IslandSoil", "SoilMat")
    terra = MeshPart("IslandTerra", "TerraMat")
    plinth = MeshPart("IslandPlinth", "PlinthMat")

    R = 0.54
    segs = 44
    rings = 9
    ring_pts, ring_uvs = [], []
    for ri in range(rings + 1):
        frac = ri / rings
        rad = R * frac
        row_p, row_u = [], []
        for j in range(segs + 1):
            th = (j / segs) * math.tau
            x = rad * math.cos(th)
            z = rad * math.sin(th)
            y_top = meadow_height(x, z, frac)
            row_p.append((x, y_top, z))
            row_u.append((0.5 + x / (2.0 * R), 0.5 + z / (2.0 * R)))
        ring_pts.append(row_p)
        ring_uvs.append(row_u)

    for ri in range(rings):
        for j in range(segs):
            p0, p1 = ring_pts[ri][j], ring_pts[ri + 1][j]
            p2, p3 = ring_pts[ri + 1][j + 1], ring_pts[ri][j + 1]
            u0, u1 = ring_uvs[ri][j], ring_uvs[ri + 1][j]
            u2, u3 = ring_uvs[ri + 1][j + 1], ring_uvs[ri][j + 1]
            grass.add_quad(p0, p3, p2, p1, uv0=u0, uv1=u3, uv2=u2, uv3=u1)

    # 软圆润草地外沿倒角厚裙边（清晰倒角阴影过渡到暗表土）
    rim_mid, rim_bot = [], []
    for j in range(segs + 1):
        th = (j / segs) * math.tau
        wobble = 0.003 * math.sin(th * 6.0)
        rx, rz = R * 1.016 * math.cos(th), R * 1.016 * math.sin(th)
        rim_mid.append((rx, -0.008 + wobble * 0.4, rz))
        rim_bot.append((R * 0.992 * math.cos(th), -0.022 + wobble, R * 0.992 * math.sin(th)))
    for j in range(segs):
        t0, t1 = ring_pts[rings][j], ring_pts[rings][j + 1]
        m0, m1 = rim_mid[j], rim_mid[j + 1]
        b0, b1 = rim_bot[j], rim_bot[j + 1]
        u0, u1 = ring_uvs[rings][j], ring_uvs[rings][j + 1]
        grass.add_quad(t0, t1, m1, m0, uv0=u0, uv1=u1, uv2=u1, uv3=u0)
        grass.add_quad(m0, m1, b1, b0, uv0=u0, uv1=u1, uv2=u1, uv3=u0)

    # 第二层：温润暖棕表土层 (y = -0.020..-0.095, r = 0.538 -> 0.486)
    soil_levels = [
        (0.538, -0.020, 1.0),
        (0.514, -0.058, 0.55),
        (0.486, -0.095, 0.12),
    ]
    soil_rings = []
    for rr, yy, v_uv in soil_levels:
        row = []
        for j in range(segs + 1):
            u_uv = j / segs
            th = u_uv * math.tau
            soft_sculpt = 1.0 + 0.012 * math.sin(th * 6.0 + yy * 10.0)
            row.append(((rr * soft_sculpt * math.cos(th), yy, rr * soft_sculpt * math.sin(th)), (u_uv, v_uv)))
        soil_rings.append(row)
    for li in range(len(soil_rings) - 1):
        for j in range(segs):
            p0, u0 = soil_rings[li][j]
            p1, u1 = soil_rings[li][j + 1]
            p2, u2 = soil_rings[li + 1][j + 1]
            p3, u3 = soil_rings[li + 1][j]
            soil.add_quad(p0, p1, p2, p3, uv0=u0, uv1=u1, uv2=u2, uv3=u3)

    # 第三层前过渡岩层 (y = -0.095..-0.155, r = 0.486 -> 0.402)
    terra_levels = [
        (0.486, -0.095, 1.0),
        (0.448, -0.126, 0.55),
        (0.402, -0.155, 0.10),
    ]
    terra_rings = []
    for rr, yy, v_uv in terra_levels:
        row = []
        for j in range(segs + 1):
            u_uv = j / segs
            th = u_uv * math.tau
            soft_sculpt = 1.0 + 0.012 * math.sin(th * 5.0 + yy * 14.0)
            row.append(((rr * soft_sculpt * math.cos(th), yy, rr * soft_sculpt * math.sin(th)), (u_uv, v_uv)))
        terra_rings.append(row)
    for li in range(len(terra_rings) - 1):
        for j in range(segs):
            p0, u0 = terra_rings[li][j]
            p1, u1 = terra_rings[li][j + 1]
            p2, u2 = terra_rings[li + 1][j + 1]
            p3, u3 = terra_rings[li + 1][j]
            terra.add_quad(p0, p1, p2, p3, uv0=u0, uv1=u1, uv2=u2, uv3=u3)

    # 底层收窄深棕岩层底座（总厚度约岛径 19%：y = +0.018..-0.212）
    add_cylinder(plinth, (0.0, -0.172, 0.0), 0.415, 0.376, 0.026, segs=36)
    add_cylinder(plinth, (0.0, -0.198, 0.0), 0.328, 0.362, 0.028, segs=36)

    write_usdz_from_parts(
        "island_base.usdz",
        "IslandBase",
        [grass, soil, terra, plinth],
        {
            "GrassMat": {"texture": "clay_meadow.png", "emissive": (0.03, 0.04, 0.02), "roughness": 0.90},
            "SoilMat": {"texture": "clay_soil.png", "emissive": (0.02, 0.01, 0.01), "roughness": 0.94},
            "TerraMat": {"texture": "clay_terracotta.png", "emissive": (0.03, 0.02, 0.01), "roughness": 0.92},
            "PlinthMat": {"texture": "clay_plinth_wood.png", "emissive": (0.02, 0.01, 0.01), "roughness": 0.84},
        },
        [
            (tex["meadow"], "clay_meadow.png"),
            (tex["soil"], "clay_soil.png"),
            (tex["terra"], "clay_terracotta.png"),
            (tex["plinth_wood"], "clay_plinth_wood.png"),
        ],
    )


def build_pond_bridge_and_puddles(tex):
    # 中景池塘（清亮松石蓝水面 + 柔和陶土岸缘）
    water = MeshPart("PondWater", "WaterMat")
    rim = MeshPart("PondRim", "TerraMat")
    add_cylinder(water, (0.0, 0.0, 0.0), 0.142, 0.142, 0.014, segs=28)
    for k in range(5):
        ang = (k / 5.0) * math.tau + 0.4
        px, pz = 0.148 * math.cos(ang), 0.148 * math.sin(ang)
        pr = 0.018 + 0.003 * math.sin(k * 1.9)
        add_sphere(rim, (px, 0.007, pz), pr, pr * 0.55, pr * 0.85, stacks=6, slices=8)
    write_usdz_from_parts(
        "pond.usdz",
        "PondModel",
        [water, rim],
        {
            "WaterMat": {"diffuse": (0.20, 0.62, 0.84), "emissive": (0.06, 0.18, 0.26), "roughness": 0.18, "metallic": 0.05, "opacity": 0.94},
            "TerraMat": {"texture": "clay_terracotta.png", "roughness": 0.90},
        },
        [(tex["terra"], "clay_terracotta.png")],
    )

    # 雨天池塘波纹（三圈清晰涟漪）
    ripples = MeshPart("PondRipples", "RippleMat", double_sided=True)
    add_ring(ripples, (0.0, 0.017, 0.0), 0.030, 0.042, thickness=0.0040, segs=28)
    add_ring(ripples, (0.0, 0.017, 0.0), 0.064, 0.078, thickness=0.0040, segs=32)
    add_ring(ripples, (0.0, 0.017, 0.0), 0.098, 0.114, thickness=0.0040, segs=34)
    write_usdz_from_parts(
        "pond_ripples.usdz",
        "PondRipples",
        [ripples],
        {"RippleMat": {"diffuse": (0.94, 0.98, 1.0), "emissive": (0.62, 0.88, 1.0), "roughness": 0.14, "opacity": 0.94}},
    )

    # 雨天广场湿润水洼（5 处镜面水洼 + 清晰涟漪环，放晴时散开消失）
    puddles = MeshPart("RainPuddles", "PuddleMat")
    puddle_rings = MeshPart("RainPuddleRings", "PuddleRingMat", double_sided=True)
    for px, pz, rx, rz in [
        (-0.14, 0.21, 0.052, 0.038),
        (0.14, 0.22, 0.048, 0.036),
        (0.0, 0.29, 0.058, 0.042),
        (-0.23, 0.28, 0.040, 0.030),
        (0.22, 0.29, 0.040, 0.030),
    ]:
        add_cylinder(puddles, (px, 0.020, pz), rx, rx, 0.0035, segs=18)
        add_ring(puddle_rings, (px, 0.024, pz), rx * 0.56, rx * 0.72, thickness=0.0025, segs=18)
    write_usdz_from_parts(
        "rain_puddles.usdz",
        "RainPuddles",
        [puddles, puddle_rings],
        {
            "PuddleMat": {"diffuse": (0.34, 0.70, 0.96), "emissive": (0.14, 0.34, 0.56), "roughness": 0.06, "metallic": 0.28, "opacity": 0.90},
            "PuddleRingMat": {"diffuse": (0.90, 0.98, 1.0), "emissive": (0.56, 0.84, 1.0), "roughness": 0.14, "opacity": 0.92},
        },
    )

    # 低矮温柔木桥（大幅降低拱高与护栏，绝不遮挡后方建筑与居民）
    wood = MeshPart("BridgeWood", "WoodMat")
    rail = MeshPart("BridgeRail", "WoodMat")
    planks = 9
    for i in range(planks):
        t = (i / (planks - 1)) - 0.5
        bx = t * 0.24
        by = 0.020 * math.cos(t * math.pi)
        pitch_z = -math.degrees(math.atan(-0.020 * math.pi * math.sin(t * math.pi) / 0.24))
        add_box(wood, (bx, by + 0.006, 0.0), 0.025, 0.011, 0.072, roll_deg=pitch_z)
        if i in (0, 2, 4, 6, 8):
            add_box(rail, (bx, by + 0.021, 0.032), 0.010, 0.022, 0.010)
            add_box(rail, (bx, by + 0.021, -0.032), 0.010, 0.022, 0.010)
    for side in (-0.032, 0.032):
        for i in range(planks - 1):
            t0 = (i / (planks - 1)) - 0.5
            t1 = ((i + 1) / (planks - 1)) - 0.5
            x0, x1 = t0 * 0.24, t1 * 0.24
            y0, y1 = 0.020 * math.cos(t0 * math.pi) + 0.031, 0.020 * math.cos(t1 * math.pi) + 0.031
            cx, cy = (x0 + x1) * 0.5, (y0 + y1) * 0.5
            ang = math.degrees(math.atan2(y1 - y0, x1 - x0))
            seg_len = math.hypot(x1 - x0, y1 - y0) + 0.004
            add_box(rail, (cx, cy, side), seg_len, 0.009, 0.010, roll_deg=ang)

    write_usdz_from_parts(
        "bridge.usdz",
        "BridgeModel",
        [wood, rail],
        {"WoodMat": {"texture": "clay_wood.png", "emissive": (0.03, 0.02, 0.01), "roughness": 0.88}},
        [(tex["wood"], "clay_wood.png")],
    )


def build_cottages_and_snow(tex):
    walls = MeshPart("CottageWalls", "WallMat")
    roof_coral = MeshPart("RoofCoral", "CoralRoofMat")
    roof_ochre = MeshPart("RoofOchre", "OchreRoofMat")
    roof_slate = MeshPart("RoofSlate", "SlateRoofMat")
    trim = MeshPart("CottageTrim", "WoodMat")
    dark_trim = MeshPart("CottageDarkTrim", "DarkTrimMat")
    day_win = MeshPart("DayWindows", "DayWinMat")

    # 3 栋放大约 25% 且高度错落的小屋（红/棕/蓝屋顶区分，居民高度约为小屋总高 1/3）
    specs = [
        ((-0.205, 0.0, 0.050), 18.0, 0.168, 0.148, 0.146, roof_coral),   # 0: Coral Bakery (~0.249 tall)
        ((0.000, 0.010, -0.055), -3.0, 0.190, 0.185, 0.162, roof_ochre),  # 1: Tall Brown Bell Cottage (~0.311 tall)
        ((0.200, 0.0, 0.040), -18.0, 0.160, 0.136, 0.138, roof_slate),   # 2: Slate Studio Cottage (~0.228 tall)
    ]
    for idx, (pos, yaw, w, h, l, rmesh) in enumerate(specs):
        add_box(walls, (pos[0], pos[1] + h * 0.5, pos[2]), w, h, l, yaw_deg=yaw)
        add_pitched_roof(rmesh, (pos[0], pos[1] + h, pos[2]), w * 1.18, l * 1.16, h * 0.68, yaw_deg=yaw)
        # 烟囱（面包屋的烟囱更厚实圆润）
        ch_w = 0.032 if idx == 0 else 0.025
        ch_off = transform_pt((w * 0.24, h + h * 0.44, -l * 0.18), pos, yaw_deg=yaw)
        add_box(trim, ch_off, ch_w, 0.050, ch_w, yaw_deg=yaw)
        # 门深色外框与暖木门扇
        door_frame = transform_pt((0.0, h * 0.275, l * 0.504), pos, yaw_deg=yaw)
        add_box(dark_trim, door_frame, w * 0.32, h * 0.53, 0.008, yaw_deg=yaw)
        door_off = transform_pt((0.0, h * 0.27, l * 0.511), pos, yaw_deg=yaw)
        add_box(trim, door_off, w * 0.25, h * 0.47, 0.010, yaw_deg=yaw)
        if idx == 0:
            # 面包屋招牌宽大暖窗 + 小雨棚（躲雨视觉焦点）
            awning_off = transform_pt((0.0, h * 0.72, l * 0.56), pos, yaw_deg=yaw)
            add_box(roof_coral, awning_off, w * 0.94, 0.014, 0.052, yaw_deg=yaw, pitch_deg=18.0)
        # 门槛石阶与两侧深色窗框 + 十字窗棂 + 浅蓝反光白天窗面
        step_off = transform_pt((0.0, 0.007, l * 0.54), pos, yaw_deg=yaw)
        add_box(trim, step_off, w * 0.36, 0.014, 0.028, yaw_deg=yaw)
        for side_x in (-w * 0.27, w * 0.27):
            wf = transform_pt((side_x, h * 0.62, l * 0.506), pos, yaw_deg=yaw)
            add_box(dark_trim, wf, 0.044, 0.044, 0.009, yaw_deg=yaw)
            # 十字窗棂
            mh = transform_pt((side_x, h * 0.62, l * 0.517), pos, yaw_deg=yaw)
            add_box(dark_trim, mh, 0.032, 0.004, 0.006, yaw_deg=yaw)
            mv = transform_pt((side_x, h * 0.62, l * 0.517), pos, yaw_deg=yaw)
            add_box(dark_trim, mv, 0.004, 0.032, 0.006, yaw_deg=yaw)
            # 百叶窗扇边框
            sh_l = transform_pt((side_x - 0.026, h * 0.62, l * 0.509), pos, yaw_deg=yaw)
            sh_r = transform_pt((side_x + 0.026, h * 0.62, l * 0.509), pos, yaw_deg=yaw)
            add_box(rmesh, sh_l, 0.009, 0.040, 0.007, yaw_deg=yaw)
            add_box(rmesh, sh_r, 0.009, 0.040, 0.007, yaw_deg=yaw)
            wp = transform_pt((side_x, h * 0.62, l * 0.513), pos, yaw_deg=yaw)
            add_box(day_win, wp, 0.032, 0.032, 0.006, yaw_deg=yaw)

    write_usdz_from_parts(
        "cottages.usdz",
        "Cottages",
        [walls, roof_coral, roof_ochre, roof_slate, trim, dark_trim, day_win],
        {
            "WallMat": {"texture": "clay_wall.png", "emissive": (0.03, 0.03, 0.02), "roughness": 0.90},
            "CoralRoofMat": {"texture": "clay_roof_coral.png", "roughness": 0.88},
            "OchreRoofMat": {"texture": "clay_roof_ochre.png", "roughness": 0.88},
            "SlateRoofMat": {"texture": "clay_roof_slate.png", "roughness": 0.88},
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
            "DarkTrimMat": {"diffuse": (0.26, 0.16, 0.10), "roughness": 0.90},
            "DayWinMat": {"diffuse": (0.62, 0.86, 0.99), "emissive": (0.10, 0.18, 0.28), "roughness": 0.14},
        },
        [
            (tex["wall"], "clay_wall.png"),
            (tex["coral"], "clay_roof_coral.png"),
            (tex["ochre"], "clay_roof_ochre.png"),
            (tex["slate"], "clay_roof_slate.png"),
            (tex["wood"], "clay_wood.png"),
        ],
    )

    # 独立面包屋暖光窗 + 屋檐下 20% 透明暖光光晕面片（下雨/夜晚明亮发光）
    bwin = MeshPart("BakeryLitWindows", "LitWindowMat")
    beave = MeshPart("BakeryEaveGlow", "EaveGlowMat", double_sided=True)
    pos0, yaw0, w0, h0, l0, _ = specs[0]
    for side_x in (-w0 * 0.27, w0 * 0.27):
        wo = transform_pt((side_x, h0 * 0.62, l0 * 0.517), pos0, yaw_deg=yaw0)
        add_box(bwin, wo, 0.035, 0.035, 0.010, yaw_deg=yaw0)
    wo_s = transform_pt((w0 * 0.514, h0 * 0.58, 0.0), pos0, yaw_deg=yaw0)
    add_box(bwin, wo_s, 0.010, 0.035, 0.035, yaw_deg=yaw0)
    ep0 = transform_pt((0.0, h0 * 0.93, l0 * 0.535), pos0, yaw_deg=yaw0)
    add_box(beave, ep0, w0 * 1.02, 0.036, 0.022, yaw_deg=yaw0)
    write_usdz_from_parts(
        "bakery_window_lit.usdz",
        "BakeryWindowLit",
        [bwin, beave],
        {
            "LitWindowMat": {"diffuse": (1.0, 0.94, 0.52), "emissive": (1.45, 1.12, 0.36), "roughness": 0.16},
            "EaveGlowMat": {"diffuse": (1.0, 0.88, 0.42), "emissive": (1.0, 0.80, 0.26), "roughness": 0.40, "opacity": 0.20},
        },
    )

    # 其余两栋小屋暖光窗 + 屋檐下 20% 透明暖光光晕面片（夜晚亮度明显高于墙面）
    win = MeshPart("LitWindows", "LitWindowMat")
    ceave = MeshPart("CottageEaveGlow", "EaveGlowMat", double_sided=True)
    for pos, yaw, w, h, l, _ in specs[1:]:
        for side_x in (-w * 0.27, w * 0.27):
            wo = transform_pt((side_x, h * 0.62, l * 0.517), pos, yaw_deg=yaw)
            add_box(win, wo, 0.035, 0.035, 0.010, yaw_deg=yaw)
        wo_s = transform_pt((w * 0.514, h * 0.58, 0.0), pos, yaw_deg=yaw)
        add_box(win, wo_s, 0.010, 0.035, 0.035, yaw_deg=yaw)
        ep = transform_pt((0.0, h * 0.93, l * 0.535), pos, yaw_deg=yaw)
        add_box(ceave, ep, w * 1.02, 0.036, 0.022, yaw_deg=yaw)
    write_usdz_from_parts(
        "cottage_windows_lit.usdz",
        "CottageWindowsLit",
        [win, ceave],
        {
            "LitWindowMat": {"diffuse": (1.0, 0.95, 0.54), "emissive": (1.45, 1.12, 0.36), "roughness": 0.16},
            "EaveGlowMat": {"diffuse": (1.0, 0.88, 0.42), "emissive": (1.0, 0.80, 0.26), "roughness": 0.40, "opacity": 0.20},
        },
    )

    snow = MeshPart("CottageSnow", "SnowMat")
    for pos, yaw, w, h, l, _ in specs:
        add_pitched_roof(snow, (pos[0], pos[1] + h + 0.008, pos[2]), w * 1.22, l * 1.20, h * 0.70, yaw_deg=yaw)
    write_usdz_from_parts(
        "cottage_snow_caps.usdz",
        "CottageSnowCaps",
        [snow],
        {"SnowMat": {"diffuse": (0.96, 0.97, 0.99), "emissive": (0.20, 0.24, 0.30), "roughness": 0.75}},
    )


def build_tree_windmill_lamps_flowers(tex):
    # 雕塑感明确 3 层阶梯树冠的大树（总高约居民 2.5 倍，深浅两绿 + 树干底部小石圈）
    trunk = MeshPart("TreeTrunk", "WoodMat")
    tstones = MeshPart("TreeStones", "StoneMat")
    canopy_bot = MeshPart("TreeCanopyLow", "CanopyLowMat")
    canopy_mid = MeshPart("TreeCanopy", "CanopyMidMat")
    canopy_top = MeshPart("TreeCanopyTop", "CanopyTopMat")
    add_cylinder(trunk, (0.0, 0.0, 0.0), 0.028, 0.017, 0.125, segs=12)
    add_cylinder(trunk, (-0.008, 0.072, 0.0), 0.009, 0.006, 0.042, segs=8, roll_deg=34.0)
    add_cylinder(trunk, (0.008, 0.080, 0.0), 0.008, 0.005, 0.038, segs=8, roll_deg=-32.0)
    for k in range(8):
        th = (k / 8.0) * math.tau
        sr = 0.043
        add_sphere(tstones, (sr * math.cos(th), 0.007, sr * math.sin(th)), 0.012, 0.008, 0.011, stacks=5, slices=8)
    # 底层宽厚裙冠
    for ox, oz in ((-0.034, 0.016), (0.034, 0.016), (0.0, -0.026)):
        add_sphere(canopy_bot, (ox, 0.098, oz), 0.056, 0.030, 0.056, stacks=8, slices=12)
    add_sphere(canopy_bot, (0.0, 0.102, 0.0), 0.084, 0.028, 0.084, stacks=9, slices=14)
    # 中层错落叶簇
    for ox, oz in ((-0.024, 0.010), (0.024, -0.010)):
        add_sphere(canopy_mid, (ox, 0.146, oz), 0.044, 0.026, 0.044, stacks=8, slices=12)
    add_sphere(canopy_mid, (0.0, 0.150, 0.0), 0.064, 0.028, 0.064, stacks=9, slices=14)
    # 顶层受光浅绿小冠
    add_sphere(canopy_top, (0.0, 0.194, 0.004), 0.042, 0.028, 0.042, stacks=8, slices=12)
    write_usdz_from_parts(
        "big_tree.usdz",
        "BigTree",
        [trunk, tstones, canopy_bot, canopy_mid, canopy_top],
        {
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.90},
            "StoneMat": {"diffuse": (0.76, 0.72, 0.66), "roughness": 0.90},
            "CanopyLowMat": {"diffuse": (0.14, 0.40, 0.18), "emissive": (0.01, 0.03, 0.01), "roughness": 0.90},
            "CanopyMidMat": {"diffuse": (0.28, 0.64, 0.25), "emissive": (0.02, 0.05, 0.02), "roughness": 0.86},
            "CanopyTopMat": {"diffuse": (0.48, 0.80, 0.30), "emissive": (0.04, 0.08, 0.02), "roughness": 0.82},
        },
        [(tex["wood"], "clay_wood.png")],
    )

    # 因果链专属干枯/绽放双态花圃（点击云朵或控制台降雨触发花开）
    dry_box = MeshPart("DryBorder", "WoodMat")
    dry_soil = MeshPart("DrySoil", "DrySoilMat")
    dry_stems = MeshPart("DryBuds", "DryBudMat")
    add_cylinder(dry_box, (0.0, 0.0, 0.0), 0.078, 0.082, 0.020, segs=16)
    add_cylinder(dry_soil, (0.0, 0.004, 0.0), 0.068, 0.068, 0.018, segs=16)
    for k in range(7):
        ang = (k / 7.0) * math.tau
        rad = 0.038 if k < 5 else 0.016
        fx, fz = rad * math.cos(ang), rad * math.sin(ang)
        add_box(dry_stems, (fx, 0.023, fz), 0.005, 0.011, 0.005, roll_deg=28.0)
        add_sphere(dry_stems, (fx + 0.004, 0.028, fz), 0.008, 0.006, 0.008, stacks=5, slices=7)
    write_usdz_from_parts(
        "flowerbed_dry.usdz",
        "FlowerbedDry",
        [dry_box, dry_soil, dry_stems],
        {
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
            "DrySoilMat": {"diffuse": (0.64, 0.54, 0.42), "roughness": 0.95},
            "DryBudMat": {"diffuse": (0.58, 0.54, 0.38), "roughness": 0.92},
        },
        [(tex["wood"], "clay_wood.png")],
    )

    bl_box = MeshPart("BloomBorder", "WoodMat")
    bl_soil = MeshPart("BloomSoil", "WetSoilMat")
    bl_leaf = MeshPart("BloomLeaf", "BloomLeafMat")
    bl_pink = MeshPart("BloomPink", "PinkMat")
    bl_gold = MeshPart("BloomGold", "GoldMat")
    bl_blue = MeshPart("BloomBlue", "BlueMat")
    add_cylinder(bl_box, (0.0, 0.0, 0.0), 0.088, 0.092, 0.022, segs=16)
    add_cylinder(bl_soil, (0.0, 0.004, 0.0), 0.078, 0.078, 0.020, segs=16)
    for k in range(12):
        ang = (k / 12.0) * math.tau
        rad = 0.050 if k < 8 else 0.022
        fx, fz = rad * math.cos(ang), rad * math.sin(ang)
        add_sphere(bl_leaf, (fx, 0.028, fz), 0.022, 0.012, 0.022, stacks=6, slices=8)
        target = [bl_pink, bl_gold, bl_blue][k % 3]
        add_sphere(target, (fx, 0.046, fz), 0.025, 0.021, 0.025, stacks=7, slices=10)
    write_usdz_from_parts(
        "flowerbed_bloom.usdz",
        "FlowerbedBloom",
        [bl_box, bl_soil, bl_leaf, bl_pink, bl_gold, bl_blue],
        {
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
            "WetSoilMat": {"diffuse": (0.28, 0.19, 0.14), "roughness": 0.65},
            "BloomLeafMat": {"diffuse": (0.18, 0.76, 0.30), "emissive": (0.06, 0.16, 0.06), "roughness": 0.75},
            "PinkMat": {"diffuse": (1.0, 0.24, 0.48), "emissive": (0.24, 0.06, 0.14), "roughness": 0.65},
            "GoldMat": {"diffuse": (1.0, 0.78, 0.10), "emissive": (0.24, 0.16, 0.02), "roughness": 0.65},
            "BlueMat": {"diffuse": (0.40, 0.52, 1.0), "emissive": (0.12, 0.16, 0.28), "roughness": 0.65},
        },
        [(tex["wood"], "clay_wood.png")],
    )

    # 广场双长椅（放晴后居民回到长椅活动）
    bench = MeshPart("PlazaBench", "WoodMat")
    add_box(bench, (0.0, 0.018, 0.0), 0.072, 0.008, 0.026)
    add_box(bench, (0.0, 0.034, -0.011), 0.072, 0.018, 0.006, pitch_deg=-8.0)
    add_box(bench, (-0.028, 0.009, 0.0), 0.008, 0.018, 0.022)
    add_box(bench, (0.028, 0.009, 0.0), 0.008, 0.018, 0.022)
    write_usdz_from_parts(
        "plaza_benches.usdz",
        "PlazaBench",
        [bench],
        {"WoodMat": {"texture": "clay_wood.png", "emissive": (0.03, 0.02, 0.01), "roughness": 0.86}},
        [(tex["wood"], "clay_wood.png")],
    )

    # 面包屋温暖炊烟团
    smoke = MeshPart("ChimneySmokeMesh", "SmokeMat")
    add_sphere(smoke, (0.0, 0.0, 0.0), 0.016, 0.014, 0.016, stacks=7, slices=10)
    add_sphere(smoke, (0.008, 0.020, -0.004), 0.020, 0.017, 0.020, stacks=7, slices=10)
    add_sphere(smoke, (-0.006, 0.044, 0.004), 0.024, 0.020, 0.024, stacks=7, slices=10)
    write_usdz_from_parts(
        "chimney_smoke.usdz",
        "ChimneySmoke",
        [smoke],
        {"SmokeMat": {"diffuse": (0.94, 0.94, 0.96), "emissive": (0.20, 0.22, 0.26), "roughness": 0.95, "opacity": 0.56}},
    )

    # 云朵投地接触影（随 3D 拖拽云朵实时偏移，增强高低景深）
    cshad = MeshPart("CloudShadowMesh", "CShadowMat")
    add_cylinder(cshad, (0.0, 0.0, 0.0), 0.14, 0.14, 0.002, segs=22)
    write_usdz_from_parts(
        "cloud_shadow.usdz",
        "CloudShadow",
        [cshad],
        {"CShadowMat": {"diffuse": (0.08, 0.10, 0.09), "roughness": 0.96, "opacity": 0.25}},
    )

    tree_snow = MeshPart("TreeSnow", "SnowMat")
    add_sphere(tree_snow, (0.0, 0.172, 0.0), 0.072, 0.036, 0.072, stacks=8, slices=14)
    add_sphere(tree_snow, (-0.038, 0.142, 0.017), 0.045, 0.026, 0.045, stacks=7, slices=12)
    add_sphere(tree_snow, (0.039, 0.144, -0.015), 0.044, 0.025, 0.044, stacks=7, slices=12)
    write_usdz_from_parts(
        "tree_snow_cap.usdz",
        "TreeSnowCap",
        [tree_snow],
        {"SnowMat": {"diffuse": (0.96, 0.97, 0.99), "emissive": (0.20, 0.24, 0.30), "roughness": 0.75}},
    )

    # 瘦高黏土风车塔身（右后独立站位，扇叶不压右侧小屋屋顶）
    wm_body = MeshPart("WindmillBody", "WallMat")
    wm_roof = MeshPart("WindmillRoof", "CoralMat")
    wm_door = MeshPart("WindmillDoor", "WoodMat")
    add_cylinder(wm_body, (0.0, 0.0, 0.0), 0.056, 0.038, 0.215, segs=16)
    add_cylinder(wm_roof, (0.0, 0.213, 0.0), 0.044, 0.005, 0.060, segs=16)
    add_box(wm_door, (0.0, 0.034, 0.050), 0.026, 0.048, 0.012)
    write_usdz_from_parts(
        "windmill_tower.usdz",
        "WindmillTower",
        [wm_body, wm_roof, wm_door],
        {
            "WallMat": {"texture": "clay_wall.png", "emissive": (0.03, 0.03, 0.02), "roughness": 0.88},
            "CoralMat": {"texture": "clay_roof_coral.png", "roughness": 0.86},
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
        },
        [
            (tex["wall"], "clay_wall.png"),
            (tex["coral"], "clay_roof_coral.png"),
            (tex["wood"], "clay_wood.png"),
        ],
    )

    hub = MeshPart("WindmillHub", "DarkWoodMat")
    sail = MeshPart("WindmillSail", "SailMat")
    add_sphere(hub, (0.0, 0.0, 0.0), 0.017, stacks=8, slices=10)
    for k in range(4):
        ang = k * 90.0
        arm_c = transform_pt((0.0, 0.059, 0.0), (0.0, 0.0, 0.0), roll_deg=ang)
        add_box(hub, arm_c, 0.010, 0.115, 0.008, roll_deg=ang)
        sail_c = transform_pt((0.019, 0.072, 0.004), (0.0, 0.0, 0.0), roll_deg=ang)
        add_box(sail, sail_c, 0.031, 0.080, 0.005, roll_deg=ang)
    write_usdz_from_parts(
        "windmill_blades.usdz",
        "WindmillBlades",
        [hub, sail],
        {
            "DarkWoodMat": {"diffuse": (0.30, 0.18, 0.11), "roughness": 0.88},
            "SailMat": {"diffuse": (0.97, 0.82, 0.52), "emissive": (0.08, 0.06, 0.03), "roughness": 0.80},
        },
    )

    # 2 盏低矮精致路灯（总高 ~0.112，约为居民 1.4 倍，不遮挡树/小屋）
    post = MeshPart("LampPost", "IronMat")
    glass = MeshPart("LampGlass", "GlassMat")
    add_cylinder(post, (0.0, 0.0, 0.0), 0.013, 0.009, 0.014, segs=12)
    add_cylinder(post, (0.0, 0.014, 0.0), 0.008, 0.006, 0.068, segs=10)
    add_box(post, (0.0, 0.108, 0.0), 0.036, 0.008, 0.036)
    add_box(glass, (0.0, 0.094, 0.0), 0.024, 0.024, 0.024)
    write_usdz_from_parts(
        "streetlamp.usdz",
        "Streetlamp",
        [post, glass],
        {
            "IronMat": {"diffuse": (0.24, 0.25, 0.28), "roughness": 0.68, "metallic": 0.35},
            "GlassMat": {"diffuse": (0.96, 0.92, 0.78), "emissive": (0.20, 0.16, 0.08), "roughness": 0.30, "opacity": 0.78},
        },
    )

    glow = MeshPart("LampGlow", "GlowMat")
    halo = MeshPart("LampHalo", "HaloMat")
    add_sphere(glow, (0.0, 0.094, 0.0), 0.018, stacks=10, slices=14)
    add_sphere(halo, (0.0, 0.094, 0.0), 0.040, stacks=10, slices=14)
    write_usdz_from_parts(
        "streetlamp_glow.usdz",
        "StreetlampGlow",
        [glow, halo],
        {
            "GlowMat": {"diffuse": (1.0, 0.92, 0.52), "emissive": (1.0, 0.86, 0.34), "roughness": 0.18, "opacity": 0.92},
            "HaloMat": {"diffuse": (1.0, 0.82, 0.28), "emissive": (1.0, 0.74, 0.18), "roughness": 0.28, "opacity": 0.42},
        },
    )

    # 8 簇红/黄/粉前景花丛 + 浅色前缘石阶与汀步石（打破前景纯色，严格置于岛缘 R=0.54 内）
    stem = MeshPart("GrassTufts", "StemMat")
    p1 = MeshPart("CoralFlowers", "PinkMat")
    p2 = MeshPart("ButterFlowers", "YellowMat")
    p3 = MeshPart("CrimsonFlowers", "RedMat")
    stone = MeshPart("MeadowStones", "StoneMat")
    rail = MeshPart("MeadowRails", "WoodMat")
    clusters = [
        (-0.27, 0.07, p3, p2),
        ( 0.27, 0.07, p1, p3),
        (-0.35, 0.24, p2, p1),
        ( 0.35, 0.24, p3, p2),
        (-0.22, 0.39, p3, p1),
        ( 0.22, 0.39, p1, p2),
        (-0.10, 0.44, p2, p3),
        ( 0.10, 0.44, p3, p1),
    ]
    for cx, cz, ma, mb in clusters:
        for ox, oz, fm in ((-0.015, -0.008, ma), (0.015, 0.006, mb), (0.0, 0.016, ma)):
            fx, fz = cx + ox, cz + oz
            add_box(stem, (fx, 0.015, fz), 0.011, 0.013, 0.011)
            add_sphere(fm, (fx, 0.025, fz), 0.018, 0.014, 0.018, stacks=6, slices=8)
    for sx, sz, w_st, l_st in [
        (-0.31, 0.34, 0.036, 0.026), (-0.27, 0.36, 0.028, 0.022),
        ( 0.31, 0.34, 0.036, 0.026), ( 0.27, 0.36, 0.028, 0.022),
        (-0.14, 0.45, 0.032, 0.022), ( 0.14, 0.45, 0.032, 0.022),
        ( 0.00, 0.45, 0.068, 0.030), ( 0.00, 0.49, 0.058, 0.024),
    ]:
        add_box(stone, (sx, 0.012, sz), w_st, 0.009, l_st)
    for side_x in (-0.11, 0.11):
        add_box(rail, (side_x, 0.020, 0.42), 0.070, 0.006, 0.007)
        add_box(rail, (side_x - 0.028, 0.013, 0.42), 0.008, 0.018, 0.008)
        add_box(rail, (side_x + 0.028, 0.013, 0.42), 0.008, 0.018, 0.008)
    write_usdz_from_parts(
        "flowers_meadow.usdz",
        "FlowersMeadow",
        [stem, p1, p2, p3, stone, rail],
        {
            "StemMat": {"diffuse": (0.24, 0.64, 0.28), "roughness": 0.86},
            "PinkMat": {"diffuse": (0.98, 0.38, 0.60), "emissive": (0.16, 0.06, 0.10), "roughness": 0.72},
            "YellowMat": {"diffuse": (1.0, 0.82, 0.16), "emissive": (0.16, 0.12, 0.02), "roughness": 0.72},
            "RedMat": {"diffuse": (0.94, 0.20, 0.24), "emissive": (0.18, 0.04, 0.05), "roughness": 0.72},
            "StoneMat": {"diffuse": (0.82, 0.79, 0.74), "roughness": 0.88},
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
        },
        [(tex["wood"], "clay_wood.png")],
    )

    # 岛面全覆盖黏土雪毯（贴合 R=0.54 与中景池塘 (0.0, 0.02) 镂空）
    isnow = MeshPart("IslandSnow", "SnowMat")
    s_R = 0.546
    s_segs = 44
    s_rings = 9
    s_grid = []
    for ri in range(s_rings + 1):
        frac = ri / s_rings
        rad = s_R * frac
        row = []
        for j in range(s_segs + 1):
            th = (j / s_segs) * math.tau
            x = rad * math.cos(th)
            z = rad * math.sin(th)
            row.append((x, meadow_height(x, z, frac) + 0.0085, z))
        s_grid.append(row)
    for ri in range(s_rings):
        for j in range(s_segs):
            p0, p1 = s_grid[ri][j], s_grid[ri + 1][j]
            p2, p3 = s_grid[ri + 1][j + 1], s_grid[ri][j + 1]
            cx = (p0[0] + p1[0] + p2[0] + p3[0]) * 0.25
            cz = (p0[2] + p1[2] + p2[2] + p3[2]) * 0.25
            if math.hypot(cx - 0.0, cz - 0.02) < 0.138:
                continue
            isnow.add_quad(p0, p3, p2, p1)
    s_rim_bot = []
    for j in range(s_segs + 1):
        th = (j / s_segs) * math.tau
        wob = 0.005 * math.sin(th * 6.0)
        s_rim_bot.append((s_R * math.cos(th), -0.022 + wob, s_R * math.sin(th)))
    for j in range(s_segs):
        isnow.add_quad(s_grid[s_rings][j], s_grid[s_rings][j + 1], s_rim_bot[j + 1], s_rim_bot[j])

    write_usdz_from_parts(
        "island_snow_cap.usdz",
        "IslandSnowCap",
        [isnow],
        {"SnowMat": {"diffuse": (0.96, 0.97, 0.99), "emissive": (0.20, 0.24, 0.30), "roughness": 0.72}},
    )


def build_living_residents_and_props():
    """生成 3 位标志性前景居民（红帽绒球/黄宽檐草帽/蓝围巾）+ 4 款日常居民 + 双层发光萤火虫 + 许愿光灯。"""
    def write_villager(usdz_name, root_name, cloak_col, hair_col, hat_kind, hat_col, scarf_col=None):
        cloak = MeshPart("ResidentCloak", "CloakMat")
        head = MeshPart("ResidentHead", "SkinMat")
        eyes = MeshPart("ResidentEyes", "EyeMat")
        hair = MeshPart("ResidentHair", "HairMat")
        hat = MeshPart("ResidentHat", "HatMat")
        shad = MeshPart("ResidentShadow", "ShadowMat")
        # 独立左右手臂子网格（肩关节枢轴在 (±0.036, 0.072, 0.005)，便于大幅挥手与抱头躲雨）
        arm_l = MeshPart("ResidentArmL", "CloakMat", origin=(-0.036, 0.072, 0.005))
        arm_r = MeshPart("ResidentArmR", "CloakMat", origin=(0.036, 0.072, 0.005))

        add_cylinder(shad, (0.0, 0.002, 0.0), 0.038, 0.038, 0.002, segs=14)
        add_cylinder(cloak, (0.0, 0.003, 0.0), 0.040, 0.024, 0.084, segs=14)
        add_sphere(arm_l, (0.0, -0.015, 0.003), 0.012, 0.022, 0.012, stacks=6, slices=8)
        add_sphere(arm_r, (0.0, -0.015, 0.003), 0.012, 0.022, 0.012, stacks=6, slices=8)
        add_sphere(head, (0.0, 0.106, 0.0), 0.034, 0.034, 0.034, stacks=10, slices=14)
        add_sphere(eyes, (-0.0095, 0.107, 0.0315), 0.0044, 0.0048, 0.0036, stacks=6, slices=8)
        add_sphere(eyes, (0.0095, 0.107, 0.0315), 0.0044, 0.0048, 0.0036, stacks=6, slices=8)

        # 后脑勺发型（完全不遮眼睛与脸部表情）
        add_sphere(hair, (0.0, 0.114, -0.012), 0.035, 0.028, 0.032, stacks=8, slices=12)

        parts = [shad, cloak, arm_l, arm_r, head, eyes, hair, hat]
        mats = {
            "ShadowMat": {"diffuse": (0.06, 0.08, 0.06), "roughness": 0.95, "opacity": 0.46},
            "CloakMat": {"diffuse": cloak_col, "emissive": (cloak_col[0] * 0.12, cloak_col[1] * 0.12, cloak_col[2] * 0.12), "roughness": 0.82},
            "SkinMat": {"diffuse": (0.92, 0.73, 0.58), "emissive": (0.05, 0.03, 0.02), "roughness": 0.82},
            "EyeMat": {"diffuse": (0.08, 0.06, 0.08), "roughness": 0.78},
            "HairMat": {"diffuse": hair_col, "emissive": (hair_col[0] * 0.05, hair_col[1] * 0.05, hair_col[2] * 0.05), "roughness": 0.86},
            "HatMat": {"diffuse": hat_col, "emissive": (hat_col[0] * 0.08, hat_col[1] * 0.08, hat_col[2] * 0.08), "roughness": 0.82},
        }

        if hat_kind == "red_pom":
            # 红帽居民：红针织毛线帽（帽檐 1.1x 头宽 r=0.0375，帽高 ~0.041 约头高 60%）+ 白色大绒球
            pom = MeshPart("ResidentPom", "PomMat")
            add_cylinder(hat, (0.0, 0.124, -0.002), 0.0375, 0.0375, 0.011, segs=16)
            add_cylinder(hat, (0.0, 0.135, -0.003), 0.0355, 0.014, 0.030, segs=16, pitch_deg=-6.0)
            add_sphere(pom, (0.0, 0.171, -0.006), 0.013, 0.013, 0.013, stacks=7, slices=10)
            parts.append(pom)
            mats["PomMat"] = {"diffuse": (0.99, 0.98, 0.97), "emissive": (0.28, 0.28, 0.28), "roughness": 0.92}
        elif hat_kind == "yellow_straw":
            # 黄帽居民：黄色宽檐草帽（帽檐直径 1.8x 头宽 r=0.061），低平帽顶
            add_cylinder(hat, (0.0, 0.130, 0.0), 0.061, 0.061, 0.006, segs=20)
            add_cylinder(hat, (0.0, 0.135, 0.0), 0.030, 0.027, 0.017, segs=16)
            band = MeshPart("HatRibbon", "RibbonMat")
            add_cylinder(band, (0.0, 0.134, 0.0), 0.0315, 0.0315, 0.006, segs=16)
            parts.append(band)
            mats["RibbonMat"] = {"diffuse": (0.86, 0.44, 0.18), "roughness": 0.85}
        elif hat_kind == "blue_scarf":
            # 蓝围巾居民：蓝色粗毛线围巾绕颈一圈 + 垂胸尾摆（长约身高 25% ≈ 0.036，宽约头宽 50% ≈ 0.034）
            add_sphere(hair, (-0.026, 0.104, -0.008), 0.016, 0.022, 0.018, stacks=6, slices=8)
            add_sphere(hair, (0.026, 0.104, -0.008), 0.016, 0.022, 0.018, stacks=6, slices=8)
            sc = scarf_col or (0.08, 0.62, 0.98)
            scarf = MeshPart("ResidentScarf", "ScarfMat")
            add_cylinder(scarf, (0.0, 0.077, 0.0), 0.036, 0.035, 0.015, segs=16)
            add_box(scarf, (0.006, 0.056, 0.034), 0.032, 0.036, 0.011, yaw_deg=6.0, pitch_deg=-8.0)
            parts.append(scarf)
            mats["ScarfMat"] = {"diffuse": sc, "emissive": (sc[0] * 0.16, sc[1] * 0.16, sc[2] * 0.16), "roughness": 0.80}
        elif hat_kind == "knit":
            add_cylinder(hat, (0.0, 0.128, -0.004), 0.036, 0.008, 0.038, segs=12, pitch_deg=-10.0)
        elif hat_kind == "beret":
            add_sphere(hat, (0.0, 0.133, -0.004), 0.036, 0.014, 0.036, stacks=8, slices=12)
        elif hat_kind == "buns":
            add_sphere(hair, (-0.026, 0.136, -0.006), 0.015, 0.015, 0.015, stacks=6, slices=10)
            add_sphere(hair, (0.026, 0.136, -0.006), 0.015, 0.015, 0.015, stacks=6, slices=10)

        write_usdz_from_parts(usdz_name, root_name, parts, mats)

    # 三位标志性居民（前排中央重点辨认）
    write_villager("villager_red_hat.usdz", "VillagerRedHat", (0.90, 0.16, 0.22), (0.20, 0.11, 0.08), "red_pom", (0.90, 0.14, 0.20))
    write_villager("villager_yellow_hat.usdz", "VillagerYellowHat", (0.96, 0.72, 0.10), (0.46, 0.20, 0.09), "yellow_straw", (0.98, 0.82, 0.24))
    write_villager("villager_blue_scarf.usdz", "VillagerBlueScarf", (0.14, 0.44, 0.90), (0.14, 0.11, 0.14), "blue_scarf", (0.14, 0.44, 0.90), scarf_col=(0.08, 0.68, 0.99))

    # 其余日常居民配色与帽饰区分（避免与三位标志性居民混淆）
    write_villager("villager_a.usdz", "VillagerA", (0.14, 0.64, 0.36), (0.22, 0.12, 0.09), "beret", (0.48, 0.84, 0.56))
    write_villager("villager_b.usdz", "VillagerB", (0.62, 0.42, 0.86), (0.14, 0.11, 0.14), "buns", (0.62, 0.42, 0.86))
    write_villager("villager_c.usdz", "VillagerC", (0.94, 0.52, 0.28), (0.42, 0.18, 0.08), "knit", (0.94, 0.74, 0.54))
    write_villager("villager_d.usdz", "VillagerD", (0.14, 0.62, 0.64), (0.22, 0.12, 0.09), "beret", (0.94, 0.42, 0.58))

    # 夜晚萤火虫（金绿发光核心 + 柔光外晕球，显著提高夜间亮度）
    ff_core = MeshPart("FireflyCore", "FireflyCoreMat")
    ff_halo = MeshPart("FireflyHalo", "FireflyHaloMat")
    add_sphere(ff_core, (0.0, 0.0, 0.0), 0.0085, stacks=6, slices=8)
    add_sphere(ff_halo, (0.0, 0.0, 0.0), 0.022, stacks=8, slices=10)
    write_usdz_from_parts(
        "firefly_dot.usdz",
        "FireflyDot",
        [ff_core, ff_halo],
        {
            "FireflyCoreMat": {"diffuse": (1.0, 0.98, 0.56), "emissive": (1.0, 0.98, 0.42), "roughness": 0.15},
            "FireflyHaloMat": {"diffuse": (0.98, 0.90, 0.28), "emissive": (0.98, 0.88, 0.22), "roughness": 0.28, "opacity": 0.54},
        },
    )

    # 专注完成 / 庆典小光灯
    lan = MeshPart("WishLanternBody", "LanternMat")
    cap = MeshPart("WishLanternCap", "CapMat")
    add_cylinder(lan, (0.0, 0.0, 0.0), 0.013, 0.016, 0.024, segs=10)
    add_cylinder(cap, (0.0, 0.024, 0.0), 0.016, 0.008, 0.006, segs=10)
    write_usdz_from_parts(
        "wish_lantern.usdz",
        "WishLantern",
        [lan, cap],
        {
            "LanternMat": {"diffuse": (1.0, 0.84, 0.44), "emissive": (1.0, 0.72, 0.24), "roughness": 0.35},
            "CapMat": {"diffuse": (0.58, 0.36, 0.22), "roughness": 0.85},
        },
    )


def build_cloud_and_faces(tex):
    cloud = MeshPart("CloudPuffs", "CloudMat")
    puffs = [
        ((0.0, 0.005, 0.0), 0.135, 0.105, 0.115),
        ((-0.115, -0.012, 0.005), 0.095, 0.082, 0.092),
        ((0.115, -0.012, 0.005), 0.095, 0.082, 0.092),
        ((-0.058, 0.068, -0.008), 0.088, 0.078, 0.085),
        ((0.058, 0.062, -0.008), 0.084, 0.075, 0.082),
        ((-0.165, -0.032, 0.0), 0.065, 0.056, 0.068),
        ((0.165, -0.032, 0.0), 0.065, 0.056, 0.068),
    ]
    for c, rx, ry, rz in puffs:
        add_sphere(cloud, c, rx, ry, rz, stacks=10, slices=14)
    write_usdz_from_parts(
        "cloud_body.usdz",
        "CloudBody",
        [cloud],
        {"CloudMat": {"texture": "clay_cloud.png", "emissive": (0.12, 0.14, 0.18), "roughness": 0.90}},
        [(tex["cloud"], "clay_cloud.png")],
    )

    eye_mat = {"EyeMat": {"diffuse": (0.07, 0.10, 0.18), "emissive": (0.01, 0.01, 0.03), "roughness": 0.88}}
    catch_mat = {"CatchMat": {"diffuse": (1.0, 1.0, 1.0), "emissive": (0.72, 0.76, 0.84), "roughness": 0.30}}
    face_mats = {**eye_mat, **catch_mat}

    eyes = MeshPart("FaceEyes", "EyeMat")
    catch = MeshPart("FaceCatch", "CatchMat")
    add_sphere(eyes, (-0.048, 0.020, 0.125), 0.016, 0.021, 0.011, stacks=8, slices=12)
    add_sphere(eyes, (0.048, 0.020, 0.125), 0.016, 0.021, 0.011, stacks=8, slices=12)
    add_sphere(catch, (-0.052, 0.027, 0.135), 0.0048, 0.0048, 0.0038, stacks=5, slices=6)
    add_sphere(catch, (0.044, 0.027, 0.135), 0.0048, 0.0048, 0.0038, stacks=5, slices=6)
    add_smooth_arc(eyes, (0.0, -0.006, 0.128), 0.025, 0.014, 0.0065, 205.0, 335.0, depth=0.008, segs=14)
    write_usdz_from_parts("cloud_face_smile.usdz", "CloudFaceSmile", [eyes, catch], face_mats)

    r_eyes = MeshPart("RainEyes", "EyeMat")
    r_catch = MeshPart("RainCatch", "CatchMat")
    add_sphere(r_eyes, (-0.048, 0.020, 0.125), 0.015, 0.017, 0.011, stacks=7, slices=10)
    add_sphere(r_eyes, (0.048, 0.020, 0.125), 0.015, 0.017, 0.011, stacks=7, slices=10)
    add_sphere(r_catch, (-0.051, 0.026, 0.135), 0.0044, 0.0044, 0.0032, stacks=5, slices=6)
    add_sphere(r_catch, (0.045, 0.026, 0.135), 0.0044, 0.0044, 0.0032, stacks=5, slices=6)
    add_box(r_eyes, (-0.048, 0.042, 0.124), 0.025, 0.006, 0.007, roll_deg=-14.0)
    add_box(r_eyes, (0.048, 0.042, 0.124), 0.025, 0.006, 0.007, roll_deg=14.0)
    add_smooth_arc(r_eyes, (0.0, -0.016, 0.128), 0.019, 0.011, 0.0065, 25.0, 155.0, depth=0.008, segs=12)
    write_usdz_from_parts("cloud_face_rain.usdz", "CloudFaceRain", [r_eyes, r_catch], face_mats)

    s_eyes = MeshPart("SleepyEyes", "EyeMat")
    add_smooth_arc(s_eyes, (-0.048, 0.022, 0.128), 0.022, 0.012, 0.0070, 200.0, 340.0, depth=0.008, segs=12)
    add_smooth_arc(s_eyes, (0.048, 0.022, 0.128), 0.022, 0.012, 0.0070, 200.0, 340.0, depth=0.008, segs=12)
    add_smooth_arc(s_eyes, (0.0, -0.010, 0.128), 0.015, 0.006, 0.0058, 200.0, 340.0, depth=0.007, segs=10)
    write_usdz_from_parts("cloud_face_sleepy.usdz", "CloudFaceSleepy", [s_eyes], face_mats)

    h_eyes = MeshPart("HappyEyes", "EyeMat")
    add_smooth_arc(h_eyes, (-0.048, 0.014, 0.128), 0.022, 0.014, 0.0072, 20.0, 160.0, depth=0.008, segs=12)
    add_smooth_arc(h_eyes, (0.048, 0.014, 0.128), 0.022, 0.014, 0.0072, 20.0, 160.0, depth=0.008, segs=12)
    add_smooth_arc(h_eyes, (0.0, -0.006, 0.128), 0.028, 0.016, 0.0070, 195.0, 345.0, depth=0.008, segs=14)
    write_usdz_from_parts("cloud_face_happy.usdz", "CloudFaceHappy", [h_eyes], face_mats)

    # 首次进入云朵外圈柔和呼吸光晕（置于云团后方 -Z，避免遮挡云朵眼睛和嘴巴，首次交互后立即隐藏）
    cglow = MeshPart("CloudOnboardingHalo", "CloudGlowMat")
    for c, rx, ry, rz in puffs:
        add_sphere(cglow, (c[0], c[1], c[2] - 0.055), rx * 1.13, ry * 1.13, rz * 0.36, stacks=8, slices=12)
    write_usdz_from_parts(
        "cloud_onboarding_glow.usdz",
        "CloudOnboardingGlow",
        [cglow],
        {"CloudGlowMat": {"diffuse": (1.0, 0.84, 0.24), "emissive": (1.0, 0.78, 0.18), "roughness": 0.90, "opacity": 0.40}},
    )


def build_wish_bubbles_and_icons():
    """生成 3D 白色心愿圆角气泡底座 + 6 个高辨识度单一大图标（蓝雨滴/橙太阳/绿风叶/浅蓝雪花/金色弯月/粉色爱心）。"""
    rim = MeshPart("WishBubbleRim", "RimMat")
    add_sphere(rim, (0.0, 0.0, -0.005), 0.049, 0.041, 0.007, stacks=10, slices=18)
    shell = MeshPart("WishBubbleBody", "BubbleMat")
    add_sphere(shell, (0.0, 0.0, 0.0), 0.045, 0.037, 0.013, stacks=10, slices=18)
    add_cylinder(shell, (0.0, -0.043, 0.0), 0.003, 0.014, 0.015, segs=8)
    write_usdz_from_parts(
        "wish_bubble_shell.usdz",
        "WishBubbleShell",
        [rim, shell],
        {
            "RimMat": {"diffuse": (0.48, 0.56, 0.68), "emissive": (0.14, 0.18, 0.24), "roughness": 0.65},
            "BubbleMat": {"diffuse": (1.0, 0.99, 0.98), "emissive": (0.62, 0.64, 0.68), "roughness": 0.45},
        },
    )

    z_ic = 0.017
    # 1. 下雨 = 蓝色雨滴
    rain_ic = MeshPart("IconRain", "RainMat")
    add_sphere(rain_ic, (0.0, -0.007, z_ic), 0.013, 0.014, 0.007, stacks=8, slices=12)
    add_cylinder(rain_ic, (0.0, 0.001, z_ic), 0.013, 0.002, 0.020, segs=12)
    write_usdz_from_parts(
        "wish_icon_rain.usdz", "WishIconRain", [rain_ic],
        {"RainMat": {"diffuse": (0.12, 0.56, 0.98), "emissive": (0.10, 0.42, 0.85), "roughness": 0.35}},
    )

    # 2. 放晴 = 橙色太阳
    sun_ic = MeshPart("IconSun", "SunMat")
    add_sphere(sun_ic, (0.0, 0.0, z_ic), 0.013, 0.013, 0.007, stacks=8, slices=12)
    for k in range(8):
        ang = k * 45.0
        pt = transform_pt((0.0, 0.019, z_ic), (0.0, 0.0, 0.0), roll_deg=ang)
        add_box(sun_ic, pt, 0.0045, 0.0085, 0.005, roll_deg=ang)
    write_usdz_from_parts(
        "wish_icon_sunny.usdz", "WishIconSunny", [sun_ic],
        {"SunMat": {"diffuse": (1.0, 0.54, 0.08), "emissive": (0.95, 0.45, 0.05), "roughness": 0.35}},
    )

    # 3. 刮风 = 绿色风叶
    wind_ic = MeshPart("IconWind", "WindMat")
    add_sphere(wind_ic, (0.002, 0.002, z_ic), 0.018, 0.010, 0.006, stacks=8, slices=12)
    add_box(wind_ic, (-0.012, -0.007, z_ic), 0.014, 0.004, 0.005, roll_deg=32.0)
    write_usdz_from_parts(
        "wish_icon_wind.usdz", "WishIconWind", [wind_ic],
        {"WindMat": {"diffuse": (0.12, 0.78, 0.34), "emissive": (0.08, 0.55, 0.22), "roughness": 0.40}},
    )

    # 4. 下雪 = 浅蓝雪花
    snow_ic = MeshPart("IconSnow", "SnowIconMat")
    for ang in (0.0, 60.0, 120.0):
        add_box(snow_ic, (0.0, 0.0, z_ic), 0.005, 0.034, 0.005, roll_deg=ang)
    add_sphere(snow_ic, (0.0, 0.0, z_ic), 0.007, 0.007, 0.006, stacks=6, slices=8)
    write_usdz_from_parts(
        "wish_icon_snow.usdz", "WishIconSnow", [snow_ic],
        {"SnowIconMat": {"diffuse": (0.36, 0.82, 1.0), "emissive": (0.24, 0.65, 0.92), "roughness": 0.30}},
    )

    # 5. 夜晚 = 金色月亮
    night_ic = MeshPart("IconNight", "MoonIconMat")
    add_smooth_arc(night_ic, (0.004, 0.0, z_ic), 0.016, 0.016, 0.009, 105.0, 275.0, depth=0.006, segs=12)
    write_usdz_from_parts(
        "wish_icon_night.usdz", "WishIconNight", [night_ic],
        {"MoonIconMat": {"diffuse": (1.0, 0.80, 0.14), "emissive": (0.95, 0.68, 0.08), "roughness": 0.30}},
    )

    # 6. 心愿完成 = 粉色爱心
    heart_ic = MeshPart("IconHeart", "HeartMat")
    add_sphere(heart_ic, (-0.0085, 0.005, z_ic), 0.010, 0.010, 0.007, stacks=7, slices=10)
    add_sphere(heart_ic, (0.0085, 0.005, z_ic), 0.010, 0.010, 0.007, stacks=7, slices=10)
    add_cylinder(heart_ic, (0.0, -0.015, z_ic), 0.002, 0.017, 0.019, segs=12)
    write_usdz_from_parts(
        "wish_icon_heart.usdz", "WishIconHeart", [heart_ic],
        {"HeartMat": {"diffuse": (1.0, 0.32, 0.58), "emissive": (0.92, 0.22, 0.48), "roughness": 0.30}},
    )


def build_weather_particles_and_rainbow():
    drop = MeshPart("RainDrop", "RainMat")
    add_cylinder(drop, (0.0, -0.029, 0.0), 0.0026, 0.0014, 0.058, segs=6, roll_deg=-9.0)
    write_usdz_from_parts(
        "rain_drop.usdz",
        "RainDrop",
        [drop],
        {"RainMat": {"diffuse": (0.62, 0.88, 1.0), "emissive": (0.38, 0.68, 0.96), "roughness": 0.15, "opacity": 0.88}},
    )

    flake = MeshPart("SnowFlake", "SnowFlakeMat")
    add_box(flake, (0.0, 0.0, 0.0), 0.028, 0.0055, 0.0055)
    add_box(flake, (0.0, 0.0, 0.0), 0.028, 0.0055, 0.0055, roll_deg=60.0)
    add_box(flake, (0.0, 0.0, 0.0), 0.028, 0.0055, 0.0055, roll_deg=-60.0)
    write_usdz_from_parts(
        "snow_flake.usdz",
        "SnowFlake",
        [flake],
        {"SnowFlakeMat": {"diffuse": (0.98, 0.99, 1.0), "emissive": (0.65, 0.74, 0.88), "roughness": 0.30}},
    )

    # 细腻菱形风叶（更清晰翠绿，保留自然叶形）
    leaf = MeshPart("WindLeaf", "LeafMat")
    add_box(leaf, (0.0, 0.0, 0.0), 0.022, 0.0030, 0.011, yaw_deg=24.0)
    write_usdz_from_parts(
        "wind_leaf.usdz",
        "WindLeaf",
        [leaf],
        {"LeafMat": {"diffuse": (0.24, 0.74, 0.32), "emissive": (0.12, 0.28, 0.10), "roughness": 0.60}},
    )

    rainbow_colors = [
        ("RbRed", (1.00, 0.20, 0.22)),
        ("RbOrg", (1.00, 0.54, 0.10)),
        ("RbYel", (1.00, 0.88, 0.14)),
        ("RbGrn", (0.20, 0.84, 0.38)),
        ("RbBlu", (0.16, 0.60, 1.00)),
        ("RbVio", (0.60, 0.34, 0.98)),
    ]
    rb_parts, rb_mats = [], {}
    for idx, (mname, col) in enumerate(rainbow_colors):
        part = MeshPart(f"Band_{idx}", mname)
        add_arch_ribbon(part, (0.0, 0.0, 0.0), 0.62 - idx * 0.028, 0.034, 0.022, arc_deg=172.0, segs=30)
        rb_parts.append(part)
        rb_mats[mname] = {"diffuse": col, "emissive": (col[0] * 0.55, col[1] * 0.55, col[2] * 0.55), "roughness": 0.42, "opacity": 0.92}
    write_usdz_from_parts("sky_rainbow.usdz", "SkyRainbow", rb_parts, rb_mats)


def build_decorations(tex):
    # 1. 花坛
    fb_wood = MeshPart("FlowerbedBorder", "WoodMat")
    fb_soil = MeshPart("FlowerbedSoil", "SoilMat")
    fb_pink = MeshPart("FbPink", "PinkMat")
    fb_gold = MeshPart("FbGold", "GoldMat")
    fb_lav = MeshPart("FbLav", "LavMat")
    add_cylinder(fb_wood, (0.0, 0.0, 0.0), 0.088, 0.092, 0.024, segs=16)
    add_cylinder(fb_soil, (0.0, 0.004, 0.0), 0.078, 0.078, 0.022, segs=16)
    for k in range(9):
        ang = (k / 9.0) * math.tau
        rad = 0.045 if k < 6 else 0.018
        fx, fz = rad * math.cos(ang), rad * math.sin(ang)
        target = [fb_pink, fb_gold, fb_lav][k % 3]
        add_sphere(target, (fx, 0.032, fz), 0.017, 0.013, 0.017, stacks=6, slices=10)
    write_usdz_from_parts(
        "deco_flowerbed.usdz",
        "DecoFlowerbed",
        [fb_wood, fb_soil, fb_pink, fb_gold, fb_lav],
        {
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
            "SoilMat": {"diffuse": (0.44, 0.32, 0.24), "roughness": 0.92},
            "PinkMat": {"diffuse": (0.96, 0.58, 0.70), "emissive": (0.10, 0.04, 0.06), "roughness": 0.76},
            "GoldMat": {"diffuse": (0.96, 0.82, 0.40), "emissive": (0.10, 0.08, 0.02), "roughness": 0.76},
            "LavMat": {"diffuse": (0.76, 0.66, 0.94), "emissive": (0.08, 0.05, 0.12), "roughness": 0.76},
        },
        [(tex["wood"], "clay_wood.png")],
    )

    # 2. 彩虹桥装饰（大幅降高、变窄、半透明，作为池塘后方轻盈弧线，不再罩住小镇）
    rb_cols = [
        ("R1", (0.96, 0.56, 0.54)),
        ("R2", (0.96, 0.78, 0.48)),
        ("R3", (0.58, 0.86, 0.68)),
        ("R4", (0.56, 0.78, 0.95)),
    ]
    rparts, rmats = [], {}
    for idx, (mn, col) in enumerate(rb_cols):
        p = MeshPart(f"Arch_{idx}", mn)
        add_arch_ribbon(p, (0.0, 0.008, 0.0), 0.125 - idx * 0.006, 0.012, 0.008, arc_deg=150.0, segs=22)
        rparts.append(p)
        rmats[mn] = {"diffuse": col, "emissive": (col[0] * 0.28, col[1] * 0.28, col[2] * 0.28), "roughness": 0.58, "opacity": 0.42}
    write_usdz_from_parts("deco_rainbow_bridge.usdz", "DecoRainbowBridge", rparts, rmats)

    # 3. 风铃装饰
    chime_wood = MeshPart("ChimeFrame", "WoodMat")
    chime_bell = MeshPart("ChimeBells", "BellMat")
    chime_top = MeshPart("ChimeTop", "TopMat")
    add_cylinder(chime_wood, (0.0, 0.0, 0.0), 0.008, 0.007, 0.170, segs=8)
    add_box(chime_wood, (0.025, 0.165, 0.0), 0.064, 0.009, 0.009)
    add_sphere(chime_top, (0.045, 0.148, 0.0), 0.021, 0.015, 0.017, stacks=8, slices=10)
    for k, dx in enumerate((-0.012, 0.0, 0.012)):
        add_cylinder(chime_bell, (0.045 + dx, 0.098 + k * 0.005, 0.0), 0.0045, 0.0045, 0.040 - k * 0.005, segs=8)
    write_usdz_from_parts(
        "deco_windchime.usdz",
        "DecoWindchime",
        [chime_wood, chime_bell, chime_top],
        {
            "WoodMat": {"texture": "clay_wood.png", "roughness": 0.88},
            "BellMat": {"diffuse": (0.64, 0.84, 0.96), "emissive": (0.14, 0.22, 0.30), "roughness": 0.35, "metallic": 0.4},
            "TopMat": {"diffuse": (0.98, 0.84, 0.54), "emissive": (0.14, 0.10, 0.04), "roughness": 0.72},
        },
        [(tex["wood"], "clay_wood.png")],
    )

    # 4. 雪人装饰（总高 ~0.089 <= 居民高度 0.078 的 1.2 倍）
    sm_white = MeshPart("SnowmanBody", "SnowMat")
    sm_scarf = MeshPart("SnowmanScarf", "ScarfMat")
    sm_nose = MeshPart("SnowmanNose", "NoseMat")
    sm_dark = MeshPart("SnowmanEyes", "DarkMat")
    add_sphere(sm_white, (0.0, 0.025, 0.0), 0.026, 0.025, 0.026, stacks=10, slices=14)
    add_sphere(sm_white, (0.0, 0.059, 0.0), 0.019, 0.018, 0.019, stacks=10, slices=14)
    add_cylinder(sm_scarf, (0.0, 0.042, 0.0), 0.020, 0.020, 0.008, segs=12)
    add_box(sm_scarf, (0.011, 0.032, 0.017), 0.009, 0.018, 0.006, roll_deg=-15.0)
    add_cylinder(sm_nose, (0.0, 0.060, 0.018), 0.0036, 0.0008, 0.012, segs=8, pitch_deg=90.0)
    add_sphere(sm_dark, (-0.0065, 0.065, 0.017), 0.0028, stacks=6, slices=8)
    add_sphere(sm_dark, (0.0065, 0.065, 0.017), 0.0028, stacks=6, slices=8)
    add_cylinder(sm_scarf, (0.0, 0.074, 0.0), 0.016, 0.012, 0.015, segs=12)
    write_usdz_from_parts(
        "deco_snowman.usdz",
        "DecoSnowman",
        [sm_white, sm_scarf, sm_nose, sm_dark],
        {
            "SnowMat": {"diffuse": (0.96, 0.97, 0.99), "emissive": (0.14, 0.16, 0.20), "roughness": 0.72},
            "ScarfMat": {"diffuse": (0.86, 0.42, 0.42), "roughness": 0.80},
            "NoseMat": {"diffuse": (0.96, 0.58, 0.28), "roughness": 0.78},
            "DarkMat": {"diffuse": (0.15, 0.16, 0.20), "roughness": 0.65},
        },
    )

    # 5. 星星灯装饰
    cord = MeshPart("StarCord", "CordMat")
    stars = MeshPart("StarLamps", "StarLampMat")
    poles = MeshPart("StarPoles", "CordMat")
    add_cylinder(poles, (-0.23, 0.0, 0.0), 0.006, 0.006, 0.22, segs=8)
    add_cylinder(poles, (0.23, 0.0, 0.0), 0.006, 0.006, 0.22, segs=8)
    segs = 12
    for i in range(segs):
        t0, t1 = (i / segs) * 2.0 - 1.0, ((i + 1) / segs) * 2.0 - 1.0
        x0, x1 = t0 * 0.23, t1 * 0.23
        y0, y1 = 0.195 + 0.025 * (t0 * t0), 0.195 + 0.025 * (t1 * t1)
        cx, cy = (x0 + x1) * 0.5, (y0 + y1) * 0.5
        ang = math.degrees(math.atan2(y1 - y0, x1 - x0))
        add_box(cord, (cx, cy, 0.0), math.hypot(x1 - x0, y1 - y0) + 0.004, 0.004, 0.004, roll_deg=ang)
    for k in range(5):
        t = (k / 4.0) * 2.0 - 1.0
        add_sphere(stars, (t * 0.185, 0.182 + 0.025 * (t * t), 0.0), 0.017, 0.017, 0.017, stacks=6, slices=8)
    write_usdz_from_parts(
        "deco_star_lights.usdz",
        "DecoStarLights",
        [poles, cord, stars],
        {
            "CordMat": {"diffuse": (0.38, 0.34, 0.32), "roughness": 0.80},
            "StarLampMat": {"diffuse": (1.0, 0.90, 0.50), "emissive": (1.0, 0.82, 0.32), "roughness": 0.25},
        },
    )


# ---------------------------------------------------------------------------
# 4. 合成 16-bit PCM WAV 音效（含 4 轨独立环境混音与专注完成钟声）
# ---------------------------------------------------------------------------
def save_wav(path: str, samples: list[float], sr: int = 22050) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        pcm = bytearray()
        for s in samples:
            val = int(max(-1.0, min(1.0, s)) * 32767.0)
            pcm.extend(struct.pack("<h", val))
        wf.writeframes(bytes(pcm))


def synthesize_audio():
    sr = 22050

    # 1. 点击云朵（清脆泡泡弹跳音 0.35s）
    n = int(sr * 0.35)
    s = []
    for i in range(n):
        t = i / sr
        env = math.exp(-t * 14.0) * min(1.0, t / 0.006)
        f = 520.0 + 380.0 * math.exp(-t * 18.0)
        s.append((math.sin(math.tau * f * t) * 0.65 + math.sin(math.tau * f * 2.0 * t) * 0.22) * env)
    save_wav(os.path.join(AUDIO_DIR, "cloud_tap.wav"), s, sr)

    # 2. 完成心愿提示音（暖心风铃琶音 C5-E5-G5-C6, 0.90s）
    notes = [(0.00, 523.25), (0.14, 659.25), (0.28, 783.99), (0.42, 1046.50)]
    n = int(sr * 0.90)
    s = [0.0] * n
    for start_t, freq in notes:
        for i in range(int(start_t * sr), n):
            dt = (i / sr) - start_t
            env = math.exp(-dt * 5.2) * min(1.0, dt / 0.008)
            s[i] += (math.sin(math.tau * freq * dt) * 0.40 + math.sin(math.tau * freq * 2.0 * dt) * 0.12) * env
    save_wav(os.path.join(AUDIO_DIR, "wish_complete.wav"), s, sr)

    # 3. 专注完成温柔钢琴单音提示（C5 -> G5 -> C6 清澈钢琴音色，1.6s）
    n = int(sr * 1.60)
    s = [0.0] * n
    piano_notes = [(0.00, 523.25, 0.52), (0.36, 783.99, 0.46), (0.72, 1046.50, 0.50)]
    for st, freq, amp in piano_notes:
        si = int(st * sr)
        for i in range(si, n):
            dt = (i / sr) - st
            env = math.exp(-dt * 3.4) * min(1.0, dt / 0.008)
            tone = (
                math.sin(math.tau * freq * dt) * 0.62
                + math.sin(math.tau * freq * 2.0 * dt) * 0.24
                + math.sin(math.tau * freq * 3.0 * dt) * 0.08
            )
            s[i] += tone * env * amp * 0.68
    save_wav(os.path.join(AUDIO_DIR, "focus_complete.wav"), s, sr)

    # 4-8. 五天气默认环境音
    dur = 4.0
    n = int(sr * dur)
    save_wav(os.path.join(AUDIO_DIR, "amb_sunny.wav"), [
        (math.sin(math.tau * 261.63 * (i / sr)) * 0.14 + math.sin(math.tau * 329.63 * (i / sr)) * 0.12 + math.sin(math.tau * 392.00 * (i / sr)) * 0.10 + math.sin(math.tau * 523.25 * (i / sr)) * (0.04 + 0.04 * math.sin(math.tau * 0.5 * (i / sr)))) * 0.65
        for i in range(n)
    ], sr)

    # 雨声轨 amb_rain.wav
    s_rain = []
    lp1, lp2 = 0.0, 0.0
    for i in range(n):
        t = i / sr
        pseudo = math.sin(i * 12.9898 + 4.1414) * 43758.5453
        white = (pseudo - math.floor(pseudo)) * 2.0 - 1.0
        lp1 = lp1 * 0.84 + white * 0.16
        lp2 = lp2 * 0.92 + lp1 * 0.08
        fade = min(1.0, t / 0.15) * min(1.0, (dur - t) / 0.15)
        patter = 0.82 + 0.18 * math.sin(math.tau * 1.25 * t)
        s_rain.append((lp1 * 0.35 + lp2 * 0.65) * patter * fade * 0.58)
    save_wav(os.path.join(AUDIO_DIR, "amb_rain.wav"), s_rain, sr)

    # 雪声轨 amb_snow.wav
    save_wav(os.path.join(AUDIO_DIR, "amb_snow.wav"), [
        (math.sin(math.tau * 293.66 * (i / sr)) * 0.12 + math.sin(math.tau * 440.0 * (i / sr)) * 0.10 + math.sin(math.tau * 880.0 * (i / sr)) * (0.05 + 0.05 * math.sin(math.tau * 1.0 * (i / sr)))) * 0.58
        for i in range(n)
    ], sr)

    # 风声轨 amb_wind.wav
    s_wind = []
    lp = 0.0
    for i in range(n):
        t = i / sr
        pseudo = math.sin(i * 78.233 + 1.7) * 29431.431
        white = (pseudo - math.floor(pseudo)) * 2.0 - 1.0
        lp = lp * 0.94 + white * 0.06
        gust = 0.45 + 0.55 * (0.5 + 0.5 * math.sin(math.tau * 0.5 * t))
        whistle = math.sin(math.tau * (210.0 + 70.0 * math.sin(math.tau * 0.5 * t)) * t) * 0.08 * gust
        fade = min(1.0, t / 0.15) * min(1.0, (dur - t) / 0.15)
        s_wind.append((lp * 1.8 * gust + whistle) * fade * 0.65)
    save_wav(os.path.join(AUDIO_DIR, "amb_wind.wav"), s_wind, sr)

    # 夜晚与虫鸣轨 amb_night.wav + amb_crickets.wav
    s_night = []
    s_crick = []
    for i in range(n):
        t = i / sr
        hum = math.sin(math.tau * 196.0 * t) * 0.13 + math.sin(math.tau * 293.66 * t) * 0.08
        chirp_env = 0.0
        for ct in (0.7, 1.9, 3.1):
            dt = abs(t - ct)
            if dt < 0.22:
                chirp_env += math.exp(-dt * 16.0) * (0.5 + 0.5 * math.sin(math.tau * 30.0 * dt))
        cricket = math.sin(math.tau * 2350.0 * t) * chirp_env * 0.16
        s_night.append((hum + cricket) * 0.62)
        s_crick.append((cricket * 1.45 + math.sin(math.tau * 174.61 * t) * 0.04) * 0.72)
    save_wav(os.path.join(AUDIO_DIR, "amb_night.wav"), s_night, sr)
    save_wav(os.path.join(AUDIO_DIR, "amb_crickets.wav"), s_crick, sr)

    # 轻音乐治愈五声音阶八音盒循环轨 amb_music.wav (4.0s)
    melody = [(0.0, 523.25), (0.5, 587.33), (1.0, 659.25), (1.5, 783.99), (2.0, 659.25), (2.5, 587.33), (3.0, 523.25), (3.5, 392.00)]
    s_music = [0.0] * n
    for idx in range(n):
        t = idx / sr
        s_music[idx] = (math.sin(math.tau * 261.63 * t) * 0.08 + math.sin(math.tau * 392.00 * t) * 0.06)
    for st, freq in melody:
        start_i = int(st * sr)
        for idx in range(start_i, min(n, start_i + int(0.85 * sr))):
            dt = (idx / sr) - st
            env = math.exp(-dt * 4.5) * min(1.0, dt / 0.015)
            s_music[idx] += (math.sin(math.tau * freq * dt) * 0.18 + math.sin(math.tau * freq * 2.0 * dt) * 0.04) * env
    save_wav(os.path.join(AUDIO_DIR, "amb_music.wav"), s_music, sr)


def main():
    os.makedirs(BUILD_DIR, exist_ok=True)
    tex = build_shared_textures()
    build_backdrop_and_celestial(tex)
    build_island_base(tex)
    build_pond_bridge_and_puddles(tex)
    build_cottages_and_snow(tex)
    build_tree_windmill_lamps_flowers(tex)
    build_living_residents_and_props()
    build_cloud_and_faces(tex)
    build_wish_bubbles_and_icons()
    build_weather_particles_and_rainbow()
    build_decorations(tex)
    synthesize_audio()

    # 清理不再使用的旧文件（如已弃用的全封闭 backdrop_dome.usdz 与半透明天际帘）
    for old_name in ("stone_path.usdz", "backdrop_dome.usdz", "horizon_glow_arc.usdz", "guide_ring.usdz"):
        old_path = os.path.join(ASSETS_DIR, old_name)
        if os.path.exists(old_path):
            os.remove(old_path)

    usdz_files = sorted(f for f in os.listdir(ASSETS_DIR) if f.endswith(".usdz"))
    wav_files = sorted(f for f in os.listdir(AUDIO_DIR) if f.endswith(".wav"))
    print(f"Generated {len(usdz_files)} USDZ models: {', '.join(usdz_files)}")
    print(f"Generated {len(wav_files)} WAV audio files: {', '.join(wav_files)}")


if __name__ == "__main__":
    main()
