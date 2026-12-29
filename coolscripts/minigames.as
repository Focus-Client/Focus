//old version not the one unleg1t showcased in discord
// he dont want to share that vibeslopped one for some reason
// its even worse ig

const double MG_PI = 3.14159265358979323846;

double mgAbs(double v) { return v < 0.0 ? -v : v; }
double mgMin(double a, double b) { return a < b ? a : b; }
double mgMax(double a, double b) { return a > b ? a : b; }
double mgRad(double deg) { return deg * MG_PI / 180.0; }
double mgSin(double x) { return double(sin(float(x))); }
double mgCos(double x) { return double(cos(float(x))); }
double mgSqrt(double v) { return v <= 0.0 ? 0.0 : double(sqrt(float(v))); }

int mgArgb(int a, int r, int g, int b) {
    return int((uint(a) << 24) | (uint(r) << 16) | (uint(g) << 8) | uint(b));
}

int mgRgb(int r, int g, int b) { return mgArgb(255, r, g, b); }

int mgShade(int color, double f) {
    int r = (color >> 16) & 0xFF;
    int g = (color >> 8) & 0xFF;
    int b = color & 0xFF;
    return mgRgb(int(mgMin(255.0, r * f)), int(mgMin(255.0, g * f)), int(mgMin(255.0, b * f)));
}

void mgQuad(double x1, double y1, double z1, double x2, double y2, double z2,
            double x3, double y3, double z3, double x4, double y4, double z4, int color) {
    // single-sided: cull is disabled while drawing, so one winding shows both faces
    gl::begin(gl::quads());
    gl::vertex(x1, y1, z1, color);
    gl::vertex(x2, y2, z2, color);
    gl::vertex(x3, y3, z3, color);
    gl::vertex(x4, y4, z4, color);
    gl::end();
}

class SphereMesh {
    int stacks;
    int slices;
    array<double> px;
    array<double> py;
    array<double> pz;
    array<double> shade;
    array<double> midSin;

    SphereMesh() {
        stacks = 10;
        slices = 16;
        double lx = 0.35;
        double ly = 0.85;
        double lz = 0.4;
        for (int i = 0; i <= stacks; i++) {
            double lat = MG_PI * (-0.5 + double(i) / stacks);
            double y = mgSin(lat);
            double r = mgCos(lat);
            for (int j = 0; j <= slices; j++) {
                double lng = 2.0 * MG_PI * double(j) / slices;
                double x = mgCos(lng) * r;
                double z = mgSin(lng) * r;
                px.insertLast(x);
                py.insertLast(y);
                pz.insertLast(z);
                shade.insertLast(0.5 + 0.5 * mgMax(0.0, x * lx + y * ly + z * lz));
            }
        }
        for (int i = 0; i < stacks; i++) {
            midSin.insertLast(mgSin(MG_PI * (-0.5 + (double(i) + 0.5) / stacks)));
        }
    }

    void draw(double radius, int color, bool striped, bool capped, bool plain) {
        int cr = (color >> 16) & 0xFF;
        int cg = (color >> 8) & 0xFF;
        int cb = color & 0xFF;
        for (int i = 0; i < stacks; i++) {
            double s = midSin[i];
            bool white = plain || (capped && s > 0.86) || (striped && mgAbs(s) > 0.45);
            int br = white ? 255 : cr;
            int bg = white ? 255 : cg;
            int bb = white ? 255 : cb;
            gl::begin(gl::quadStrip());
            for (int j = 0; j <= slices; j++) {
                int a = (i + 1) * (slices + 1) + j;
                int b = i * (slices + 1) + j;
                gl::vertex(px[a] * radius, py[a] * radius, pz[a] * radius,
                           mgRgb(int(br * shade[a]), int(bg * shade[a]), int(bb * shade[a])));
                gl::vertex(px[b] * radius, py[b] * radius, pz[b] * radius,
                           mgRgb(int(br * shade[b]), int(bg * shade[b]), int(bb * shade[b])));
            }
            gl::end();
        }
    }
}

const double HOOP_GRAVITY = 0.045;
const double HOOP_RING_RADIUS = 0.5;
const int HOOP_MAX_BALLS = 12;
const double HOOP_BOARD_HALF_W = 0.9;
const double HOOP_BOARD_HALF_H = 0.6;
const double HOOP_BALL_RADIUS = 0.13;

class HoopBall {
    double x = 0.0;
    double y = 0.0;
    double z = 0.0;
    double px = 0.0;
    double py = 0.0;
    double pz = 0.0;
    double mx = 0.0;
    double my = 0.0;
    double mz = 0.0;
    int ticks = 0;
    bool scored = false;
}

class Basketball : Module {
    int sPower = settings::addNumber("Power", 1.0, 0.4, 2.0, 0.05);
    int sDistance = settings::addNumber("Hoop Distance", 6.0, 3.0, 12.0, 1.0);

    bool hoopPlaced = false;
    double hoopX = 0.0;
    double hoopY = 0.0;
    double hoopZ = 0.0;
    double boardX = 0.0;
    double boardY = 0.0;
    double boardZ = 0.0;
    double groundY = 0.0;
    double dirX = 0.0;
    double dirZ = 0.0;
    double rightX = 0.0;
    double rightZ = 0.0;
    double vx = 0.0;
    double vy = 0.0;
    double vz = 0.0;
    int score = 0;
    int streak = 0;
    int64 lastTickMs = 0;
    array<HoopBall@> balls;
    SphereMesh mesh;

    Basketball() { super("Basketball", "Throw balls through a hoop", "Visual"); }

    void onEnable() {
        balls.resize(0);
        score = 0;
        streak = 0;
        lastTickMs = client::time();
        placeHoop();
    }

    void onDisable() {
        balls.resize(0);
        hoopPlaced = false;
    }

    void placeHoop() {
        if (!player::inWorld()) {
            hoopPlaced = false;
            return;
        }
        double yaw = mgRad(player::yaw());
        double fx = -mgSin(yaw);
        double fz = mgCos(yaw);
        double dist = settings::getNumber(sDistance);

        hoopX = player::x() + fx * dist;
        hoopZ = player::z() + fz * dist;
        groundY = double(floor(float(player::y())));
        hoopY = groundY + 3.05;

        dirX = -fx;
        dirZ = -fz;
        rightX = -dirZ;
        rightZ = dirX;

        boardX = hoopX - dirX * 0.28;
        boardZ = hoopZ - dirZ * 0.28;
        boardY = hoopY + 0.5;
        hoopPlaced = true;
    }

    double partial() {
        return mgMin(1.0, mgMax(0.0, double(client::time() - lastTickMs) / 50.0));
    }

    void onTick() {
        if (!player::inWorld() || !hoopPlaced) return;
        lastTickMs = client::time();

        for (int i = int(balls.length()) - 1; i >= 0; i--) {
            HoopBall@ b = balls[i];
            b.px = b.x;
            b.py = b.y;
            b.pz = b.z;
            b.x += b.mx;
            b.y += b.my;
            b.z += b.mz;
            b.my -= HOOP_GRAVITY;
            b.mx *= 0.995;
            b.mz *= 0.995;

            double dPrev = (b.px - boardX) * dirX + (b.pz - boardZ) * dirZ;
            double dCur = (b.x - boardX) * dirX + (b.z - boardZ) * dirZ;
            double vDotN = b.mx * dirX + b.mz * dirZ;
            if (vDotN < 0.0 && dPrev > HOOP_BALL_RADIUS && dCur <= HOOP_BALL_RADIUS) {
                double relRight = (b.x - boardX) * rightX + (b.z - boardZ) * rightZ;
                double relUp = b.y - boardY;
                if (mgAbs(relRight) <= HOOP_BOARD_HALF_W && mgAbs(relUp) <= HOOP_BOARD_HALF_H) {
                    b.mx -= 2.0 * vDotN * dirX;
                    b.mz -= 2.0 * vDotN * dirZ;
                    b.mx *= 0.55;
                    b.mz *= 0.55;
                    b.my *= 0.75;
                    double push = HOOP_BALL_RADIUS - dCur;
                    b.x += dirX * push;
                    b.z += dirZ * push;
                }
            }

            if (!b.scored && b.py > hoopY && b.y <= hoopY && b.my < 0.0) {
                double dx = b.x - hoopX;
                double dz = b.z - hoopZ;
                if (dx * dx + dz * dz < HOOP_RING_RADIUS * HOOP_RING_RADIUS) {
                    b.scored = true;
                    score++;
                    streak++;
                    sound::playAt("random.orb", 0.7f, 1.4f + float(mgMin(double(streak), 8.0)) * 0.05f);
                }
            }

            b.ticks++;
            if (b.ticks > 140 || b.y < groundY - 2.0) {
                if (!b.scored) streak = 0;
                balls.removeAt(i);
            }
        }
    }

    void onLeftClick() {
        if (!player::inWorld() || !hoopPlaced) return;
        if (balls.length() >= uint(HOOP_MAX_BALLS)) balls.removeAt(0);

        double yaw = mgRad(player::yaw());
        double pitch = mgRad(player::pitch());
        double lx = -mgSin(yaw) * mgCos(pitch);
        double ly = -mgSin(pitch);
        double lz = mgCos(yaw) * mgCos(pitch);

        double sp = settings::getNumber(sPower);
        HoopBall@ b = HoopBall();
        b.x = player::x() + lx * 0.4;
        b.y = player::y() + (player::isSneaking() ? 1.54 : 1.62) + ly * 0.4;
        b.z = player::z() + lz * 0.4;
        b.px = b.x;
        b.py = b.y;
        b.pz = b.z;
        b.mx = lx * sp;
        b.my = ly * sp + 0.12;
        b.mz = lz * sp;
        balls.insertLast(b);

        sound::playAt("random.bow", 0.5f, 1.6f);
    }

    void edge(double x1, double y1, double z1, double x2, double y2, double z2,
              double ox, double oy, double oz, int color) {
        mgQuad(x1 + ox, y1 + oy, z1 + oz, x2 + ox, y2 + oy, z2 + oz,
               x2 - ox, y2 - oy, z2 - oz, x1 - ox, y1 - oy, z1 - oz, color);
    }

    void rectOutline(double cx, double cy, double cz, double hw, double hh, double width, int color) {
        double x1 = cx - rightX * hw - vx;
        double z1 = cz - rightZ * hw - vz;
        double x2 = cx + rightX * hw - vx;
        double z2 = cz + rightZ * hw - vz;
        double bot = cy - hh - vy;
        double top = cy + hh - vy;
        double rx = rightX * width;
        double rz = rightZ * width;
        edge(x1, bot, z1, x2, bot, z2, 0.0, width, 0.0, color);
        edge(x1, top, z1, x2, top, z2, 0.0, width, 0.0, color);
        edge(x1, bot, z1, x1, top, z1, rx, 0.0, rz, color);
        edge(x2, bot, z2, x2, top, z2, rx, 0.0, rz, color);
    }

    void drawHoop() {
        int orange = mgArgb(242, 255, 128, 0);
        int boardColor = mgArgb(140, 230, 230, 242);
        int gray = mgRgb(140, 140, 148);

        double px = boardX - vx;
        double pz = boardZ - vz;
        double bottom = groundY - vy;
        double top = boardY - HOOP_BOARD_HALF_H - vy;
        mgQuad(px - rightX * 0.04, bottom, pz - rightZ * 0.04, px + rightX * 0.04, bottom, pz + rightZ * 0.04,
               px + rightX * 0.04, top, pz + rightZ * 0.04, px - rightX * 0.04, top, pz - rightZ * 0.04, gray);
        mgQuad(px - dirX * 0.04, bottom, pz - dirZ * 0.04, px + dirX * 0.04, bottom, pz + dirZ * 0.04,
               px + dirX * 0.04, top, pz + dirZ * 0.04, px - dirX * 0.04, top, pz - dirZ * 0.04, gray);

        double lx = px - rightX * HOOP_BOARD_HALF_W;
        double lz = pz - rightZ * HOOP_BOARD_HALF_W;
        double rx = px + rightX * HOOP_BOARD_HALF_W;
        double rz = pz + rightZ * HOOP_BOARD_HALF_W;
        double by = boardY - vy;
        mgQuad(lx, by - HOOP_BOARD_HALF_H, lz, rx, by - HOOP_BOARD_HALF_H, rz,
               rx, by + HOOP_BOARD_HALF_H, rz, lx, by + HOOP_BOARD_HALF_H, lz, boardColor);

        rectOutline(boardX, boardY, boardZ, HOOP_BOARD_HALF_W, HOOP_BOARD_HALF_H, 0.018, orange);
        rectOutline(boardX, boardY - 0.15, boardZ, 0.28, 0.2, 0.015, orange);

        double cx = hoopX - vx;
        double cy = hoopY - vy;
        double cz = hoopZ - vz;
        int ring = mgRgb(255, 115, 0);
        for (int a = 0; a < 360; a += 12) {
            double r0 = mgRad(a);
            double r1 = mgRad(a + 12);
            double c0 = mgCos(r0);
            double s0 = mgSin(r0);
            double c1 = mgCos(r1);
            double s1 = mgSin(r1);
            mgQuad(cx + c0 * 0.475, cy, cz + s0 * 0.475, cx + c1 * 0.475, cy, cz + s1 * 0.475,
                   cx + c1 * 0.525, cy, cz + s1 * 0.525, cx + c0 * 0.525, cy, cz + s0 * 0.525, ring);
            mgQuad(cx + c0 * 0.525, cy - 0.02, cz + s0 * 0.525, cx + c1 * 0.525, cy - 0.02, cz + s1 * 0.525,
                   cx + c1 * 0.525, cy + 0.02, cz + s1 * 0.525, cx + c0 * 0.525, cy + 0.02, cz + s0 * 0.525, ring);
        }

        int netColor = mgArgb(180, 255, 255, 255);
        gl::begin(gl::lines());
        for (int a = 0; a < 360; a += 30) {
            double r = mgRad(a);
            gl::vertex(cx + mgCos(r) * HOOP_RING_RADIUS, cy, cz + mgSin(r) * HOOP_RING_RADIUS, netColor);
            gl::vertex(cx + mgCos(r) * HOOP_RING_RADIUS * 0.35, cy - 0.45, cz + mgSin(r) * HOOP_RING_RADIUS * 0.35, netColor);
        }
        gl::end();
    }

    void drawBall(HoopBall@ b, double pt) {
        double ix = b.px + (b.x - b.px) * pt - vx;
        double iy = b.py + (b.y - b.py) * pt - vy;
        double iz = b.pz + (b.z - b.pz) * pt - vz;
        gl::push();
        gl::translate(ix, iy, iz);
        mesh.draw(HOOP_BALL_RADIUS, mgRgb(230, 107, 33), false, false, false);

        int seam = mgArgb(217, 20, 10, 5);
        double sr = HOOP_BALL_RADIUS * 1.004;
        gl::begin(gl::lineLoop());
        for (int a = 0; a < 360; a += 30) {
            double r = mgRad(a);
            gl::vertex(mgCos(r) * sr, 0.0, mgSin(r) * sr, seam);
        }
        gl::end();
        gl::begin(gl::lineLoop());
        for (int a = 0; a < 360; a += 30) {
            double r = mgRad(a);
            gl::vertex(mgCos(r) * sr, mgSin(r) * sr, 0.0, seam);
        }
        gl::end();
        gl::pop();
    }

    void onRender3D() {
        if (!hoopPlaced || !player::inWorld()) return;
        vx = render::camX();
        vy = render::camY();
        vz = render::camZ();
        double pt = partial();

        gl::push();
        gl::disableTexture();
        gl::disableCull();
        gl::startBlend();
        gl::enableDepth();

        drawHoop();
        for (uint i = 0; i < balls.length(); i++) drawBall(balls[i], pt);

        gl::endBlend();
        gl::enableCull();
        gl::enableTexture();
        gl::resetColor();
        gl::pop();
    }

    void onRender2D() {
        if (!hoopPlaced || !player::inWorld()) return;
        string text = "Basketball | Score: " + score + " | Streak: " + streak;
        float w = float(render::textWidth(text));
        render::text(text, float(render::screenWidth()) * 0.5f - w * 0.5f, 6.0f, mgRgb(255, 255, 255));
    }
}

const double POOL_PL = 3.4;
const double POOL_PW = 1.7;
const double POOL_R = 0.075;
const double POOL_POCKET_R = 0.14;
const double POOL_CUSH = 0.07;
const double POOL_RAIL = 0.17;
const double POOL_RAIL_TOP = 0.095;
const double POOL_APRON_DROP = 0.34;
const double POOL_POCKET_VIS = 0.115;
const double POOL_POCKET_MOUTH = 0.150;
const double POOL_CUSHION = 0.9;
const double POOL_FRICTION = 0.996;
const double POOL_STOP_EPS = 0.05;
const double POOL_MAXV = 4.2;
const int POOL_SUBSTEPS = 12;
const double POOL_STEP = 1.0 / 240.0;
const double POOL_CHARGE_PER_TICK = 4.2 / 22.0;

const int POOL_C_BED = mgRgb(48, 158, 88);
const int POOL_C_CUSHION = mgRgb(38, 132, 74);
const int POOL_C_RAIL = mgRgb(156, 101, 55);
const int POOL_C_APRON = mgRgb(104, 65, 34);
const int POOL_C_SIGHT = mgRgb(232, 201, 140);
const int POOL_C_POCKET_RIM = mgRgb(214, 174, 104);

int poolColor(int n) {
    int c = n >= 9 ? n - 8 : n;
    switch (c) {
        case 1: return mgRgb(0xF2, 0xC2, 0x00);
        case 2: return mgRgb(0x22, 0x46, 0xC8);
        case 3: return mgRgb(0xCC, 0x22, 0x22);
        case 4: return mgRgb(0x7A, 0x2A, 0x9A);
        case 5: return mgRgb(0xE8, 0x7A, 0x18);
        case 6: return mgRgb(0x1F, 0x8A, 0x3B);
        case 7: return mgRgb(0x8A, 0x2A, 0x2A);
        case 8: return mgRgb(0x12, 0x12, 0x12);
    }
    return mgRgb(255, 255, 255);
}

class PoolBall {
    double x = 0.0;
    double z = 0.0;
    double vx = 0.0;
    double vz = 0.0;
    double prevX = 0.0;
    double prevZ = 0.0;
    bool active = true;
    int number = 0;
    int color = 0;
    bool striped = false;

    PoolBall(int n) {
        number = n;
        color = poolColor(n);
        striped = n >= 9 && n <= 15;
    }
}

class Pool : Module {
    int sAim = settings::addBool("Aim Line", true);
    int sDistance = settings::addNumber("Table Distance", 1.2, 1.0, 5.0, 0.1);

    bool placed = false;
    double fX = 0.0;
    double fZ = 0.0;
    double rrX = 0.0;
    double rrZ = 0.0;
    double originX = 0.0;
    double originZ = 0.0;
    double topY = 0.0;
    double vx = 0.0;
    double vy = 0.0;
    double vz = 0.0;

    array<PoolBall@> balls;
    array<double> pocketX;
    array<double> pocketZ;
    bool charging = false;
    double power = 0.0;
    bool ballInHand = false;
    bool aimValid = false;
    double aimX = 0.0;
    double aimZ = 0.0;
    int pots = 0;
    int shots = 0;
    string message = "";
    int64 messageUntil = 0;
    int64 rerackAt = 0;
    int64 lastTickMs = 0;
    SphereMesh mesh;

    Pool() {
        super("8-Ball Pool", "Play pool on a virtual table", "Visual");
        for (int i = 0; i < 6; i++) {
            pocketX.insertLast((i % 3) * POOL_PL / 2.0);
            pocketZ.insertLast(i < 3 ? 0.0 : POOL_PW);
        }
    }

    void onEnable() {
        lastTickMs = client::time();
        placeTable();
    }

    void onDisable() {
        placed = false;
        charging = false;
        power = 0.0;
    }

    void placeTable() {
        if (!player::inWorld()) {
            placed = false;
            return;
        }
        double yaw = mgRad(player::yaw());
        fX = -mgSin(yaw);
        fZ = mgCos(yaw);
        rrX = -fZ;
        rrZ = fX;

        double dist = settings::getNumber(sDistance);
        double centerX = player::x() + fX * dist;
        double centerZ = player::z() + fZ * dist;
        originX = centerX - rrX * (POOL_PW / 2.0);
        originZ = centerZ - rrZ * (POOL_PW / 2.0);
        topY = double(floor(float(player::y()))) + 0.9;
        placed = true;
        rack();
    }

    PoolBall@ byNumber(int n) {
        for (uint i = 0; i < balls.length(); i++) {
            if (balls[i].number == n) return balls[i];
        }
        return balls[0];
    }

    void rack() {
        balls.resize(0);
        for (int i = 0; i < 16; i++) balls.insertLast(PoolBall(i));
        balls[0].x = POOL_PL * 0.26;
        balls[0].z = POOL_PW / 2.0;

        array<int> order = {1, 9, 2, 10, 8, 3, 11, 4, 12, 5, 13, 6, 14, 7, 15};
        double footX = POOL_PL * 0.70;
        double footZ = POOL_PW / 2.0;
        double spacing = 2.0 * POOL_R + 0.004;
        int idx = 0;
        for (int row = 0; row < 5; row++) {
            for (int i = 0; i <= row; i++) {
                PoolBall@ b = byNumber(order[idx++]);
                b.x = footX + row * spacing * 0.8660254037844386;
                b.z = footZ + (i - row / 2.0) * spacing;
            }
        }
        for (uint i = 0; i < balls.length(); i++) {
            balls[i].prevX = balls[i].x;
            balls[i].prevZ = balls[i].z;
        }
        pots = 0;
        shots = 0;
        ballInHand = false;
        rerackAt = 0;
    }

    double wx(double lx, double lz) { return originX + fX * lx + rrX * lz; }
    double wz(double lx, double lz) { return originZ + fZ * lx + rrZ * lz; }

    void setMessage(const string &in m) {
        message = m;
        messageUntil = client::time() + 2200;
    }

    double partial() {
        return mgMin(1.0, mgMax(0.0, double(client::time() - lastTickMs) / 50.0));
    }

    bool ballsStopped() {
        for (uint i = 0; i < balls.length(); i++) {
            if (balls[i].active && (balls[i].vx != 0.0 || balls[i].vz != 0.0)) return false;
        }
        return true;
    }

    bool objectBallsCleared() {
        for (uint i = 0; i < balls.length(); i++) {
            if (balls[i].number != 0 && balls[i].active) return false;
        }
        return true;
    }

    void onPocketed(PoolBall@ b) {
        bool isCue = b.number == 0;
        if (isCue) {
            ballInHand = true;
            setMessage("Scratch! Aim at the table and right-click to place the cue ball");
        } else {
            pots++;
            if (b.number == 8) setMessage("8-ball down!");
        }
        sound::playAt(isCue ? "random.break" : "random.orb", 0.7f, isCue ? 0.8f : 1.35f);
    }

    void step() {
        for (uint i = 0; i < balls.length(); i++) {
            PoolBall@ b = balls[i];
            if (!b.active) continue;
            b.x += b.vx * POOL_STEP;
            b.z += b.vz * POOL_STEP;
            b.vx *= POOL_FRICTION;
            b.vz *= POOL_FRICTION;
            if (b.vx * b.vx + b.vz * b.vz < POOL_STOP_EPS * POOL_STOP_EPS) {
                b.vx = 0.0;
                b.vz = 0.0;
            }
        }

        for (uint i = 0; i < balls.length(); i++) {
            PoolBall@ a = balls[i];
            if (!a.active) continue;
            for (uint j = i + 1; j < balls.length(); j++) {
                PoolBall@ c = balls[j];
                if (!c.active) continue;
                double dx = c.x - a.x;
                double dz = c.z - a.z;
                double d2 = dx * dx + dz * dz;
                double minDist = 2.0 * POOL_R;
                if (d2 <= 0.0 || d2 >= minDist * minDist) continue;
                double d = mgSqrt(d2);
                double nx = dx / d;
                double nz = dz / d;
                double overlap = minDist - d;
                a.x -= nx * overlap / 2.0;
                a.z -= nz * overlap / 2.0;
                c.x += nx * overlap / 2.0;
                c.z += nz * overlap / 2.0;
                double aN = a.vx * nx + a.vz * nz;
                double cN = c.vx * nx + c.vz * nz;
                if (cN - aN >= 0.0) continue;
                a.vx += (cN - aN) * nx;
                a.vz += (cN - aN) * nz;
                c.vx += (aN - cN) * nx;
                c.vz += (aN - cN) * nz;
                a.vx *= 0.99;
                a.vz *= 0.99;
                c.vx *= 0.99;
                c.vz *= 0.99;
            }
        }

        for (uint i = 0; i < balls.length(); i++) {
            PoolBall@ b = balls[i];
            if (!b.active) continue;
            bool pocketed = false;
            for (int p = 0; p < 6; p++) {
                double dx = b.x - pocketX[p];
                double dz = b.z - pocketZ[p];
                if (dx * dx + dz * dz <= POOL_POCKET_R * POOL_POCKET_R) {
                    b.active = false;
                    b.vx = 0.0;
                    b.vz = 0.0;
                    onPocketed(b);
                    pocketed = true;
                    break;
                }
            }
            if (pocketed) continue;
            if (b.x < POOL_R) {
                b.x = POOL_R;
                b.vx = -b.vx * POOL_CUSHION;
            } else if (b.x > POOL_PL - POOL_R) {
                b.x = POOL_PL - POOL_R;
                b.vx = -b.vx * POOL_CUSHION;
            }
            if (b.z < POOL_R) {
                b.z = POOL_R;
                b.vz = -b.vz * POOL_CUSHION;
            } else if (b.z > POOL_PW - POOL_R) {
                b.z = POOL_PW - POOL_R;
                b.vz = -b.vz * POOL_CUSHION;
            }
        }
    }

    void onTick() {
        if (!placed || !player::inWorld()) return;
        lastTickMs = client::time();

        for (uint i = 0; i < balls.length(); i++) {
            balls[i].prevX = balls[i].x;
            balls[i].prevZ = balls[i].z;
        }

        for (int s = 0; s < POOL_SUBSTEPS; s++) step();

        if (objectBallsCleared()) {
            if (rerackAt == 0) rerackAt = client::time() + 1400;
            else if (client::time() >= rerackAt) rack();
        } else {
            rerackAt = 0;
        }

        if (charging) {
            if (balls[0].active && ballsStopped()) {
                power = mgMin(POOL_MAXV, power + POOL_CHARGE_PER_TICK);
            } else {
                charging = false;
                power = 0.0;
            }
        }
    }

    void updateAim(double eyeX, double eyeY, double eyeZ) {
        aimValid = false;
        double yaw = mgRad(player::yaw());
        double pitch = mgRad(player::pitch());
        double lookX = -mgSin(yaw) * mgCos(pitch);
        double lookY = -mgSin(pitch);
        double lookZ = mgCos(yaw) * mgCos(pitch);
        if (lookY >= -0.02) return;
        double planeY = topY + POOL_R;
        double t = (planeY - eyeY) / lookY;
        if (t <= 0.0) return;
        double dx = eyeX + lookX * t - originX;
        double dz = eyeZ + lookZ * t - originZ;
        aimX = dx * fX + dz * fZ;
        aimZ = dx * rrX + dz * rrZ;
        aimValid = true;
    }

    void fireCue() {
        PoolBall@ cue = balls[0];
        double dx = aimX - cue.x;
        double dz = aimZ - cue.z;
        double d = mgSqrt(dx * dx + dz * dz);
        if (d < 0.02) return;
        cue.vx = dx / d * power;
        cue.vz = dz / d * power;
        shots++;
    }

    bool placeCue(double lx, double lz) {
        lx = mgMax(POOL_R, mgMin(POOL_PL - POOL_R, lx));
        lz = mgMax(POOL_R, mgMin(POOL_PW - POOL_R, lz));
        for (uint i = 0; i < balls.length(); i++) {
            PoolBall@ b = balls[i];
            if (b.number == 0 || !b.active) continue;
            double dx = b.x - lx;
            double dz = b.z - lz;
            if (dx * dx + dz * dz < 4.0 * POOL_R * POOL_R) return false;
        }
        PoolBall@ cue = balls[0];
        cue.x = lx;
        cue.z = lz;
        cue.vx = 0.0;
        cue.vz = 0.0;
        cue.active = true;
        cue.prevX = lx;
        cue.prevZ = lz;
        return true;
    }

    void onRightClick() {
        if (!placed || !player::inWorld()) return;
        updateAim(player::x(), player::y() + (player::isSneaking() ? 1.54 : 1.62), player::z());

        if (ballInHand) {
            if (aimValid && placeCue(aimX, aimZ)) ballInHand = false;
            return;
        }

        if (!balls[0].active || !ballsStopped()) return;

        if (!charging) {
            if (aimValid) {
                charging = true;
                power = 0.0;
            }
            return;
        }

        if (aimValid) fireCue();
        charging = false;
        power = 0.0;
    }

    void predict(double cx, double cz, double dx, double dz, double &out endX, double &out endZ, int &out hit) {
        double best = 1e18;
        hit = -1;

        if (dx > 1e-6) best = mgMin(best, (POOL_PL - POOL_R - cx) / dx);
        else if (dx < -1e-6) best = mgMin(best, (POOL_R - cx) / dx);
        if (dz > 1e-6) best = mgMin(best, (POOL_PW - POOL_R - cz) / dz);
        else if (dz < -1e-6) best = mgMin(best, (POOL_R - cz) / dz);

        for (uint i = 0; i < balls.length(); i++) {
            PoolBall@ c = balls[i];
            if (!c.active || c.number == 0) continue;
            double fx = cx - c.x;
            double fz = cz - c.z;
            double b = 2.0 * (fx * dx + fz * dz);
            double cc = fx * fx + fz * fz - 4.0 * POOL_R * POOL_R;
            double disc = b * b - 4.0 * cc;
            if (disc < 0.0) continue;
            double t = (-b - mgSqrt(disc)) / 2.0;
            if (t > 1e-4 && t < best) {
                best = t;
                hit = int(i);
            }
        }

        if (best >= 1e17 || best < 0.0) best = 0.3;
        endX = cx + dx * best;
        endZ = cz + dz * best;
    }

    void pv(double lx, double lz, double y, int color) {
        gl::vertex(wx(lx, lz) - vx, y - vy, wz(lx, lz) - vz, color);
    }

    void quadL(double x1, double z1, double y1, double x2, double z2, double y2,
               double x3, double z3, double y3, double x4, double z4, double y4, int color) {
        mgQuad(wx(x1, z1) - vx, y1 - vy, wz(x1, z1) - vz, wx(x2, z2) - vx, y2 - vy, wz(x2, z2) - vz,
               wx(x3, z3) - vx, y3 - vy, wz(x3, z3) - vz, wx(x4, z4) - vx, y4 - vy, wz(x4, z4) - vz, color);
    }

    void flatRect(double x1, double z1, double x2, double z2, double y, int color) {
        quadL(x1, z1, y, x2, z1, y, x2, z2, y, x1, z2, y, color);
    }

    void ribbonL(double x1, double z1, double x2, double z2, double y, double halfWidth, int color) {
        double dx = x2 - x1;
        double dz = z2 - z1;
        double len = mgSqrt(dx * dx + dz * dz);
        if (len < 1e-6) return;
        double nx = -dz / len * halfWidth;
        double nz = dx / len * halfWidth;
        quadL(x1 + nx, z1 + nz, y, x2 + nx, z2 + nz, y, x2 - nx, z2 - nz, y, x1 - nx, z1 - nz, y, color);
    }

    void ringL(double lx, double lz, double radius, double y, double halfWidth, int color) {
        for (int a = 0; a < 360; a += 30) {
            double r0 = mgRad(a);
            double r1 = mgRad(a + 20);
            ribbonL(lx + mgCos(r0) * radius, lz + mgSin(r0) * radius,
                    lx + mgCos(r1) * radius, lz + mgSin(r1) * radius, y, halfWidth, color);
        }
    }

    void pocket(double lx, double lz, double y) {
        int inner = mgShade(POOL_C_POCKET_RIM, 0.72);
        int hole = mgRgb(10, 10, 10);
        for (int a = 0; a < 360; a += 30) {
            double r0 = mgRad(a);
            double r1 = mgRad(a + 20);
            double c0 = mgCos(r0);
            double s0 = mgSin(r0);
            double c1 = mgCos(r1);
            double s1 = mgSin(r1);
            quadL(lx + c0 * POOL_POCKET_VIS, lz + s0 * POOL_POCKET_VIS, y + 0.002,
                  lx + c1 * POOL_POCKET_VIS, lz + s1 * POOL_POCKET_VIS, y + 0.002,
                  lx + c1 * POOL_POCKET_MOUTH, lz + s1 * POOL_POCKET_MOUTH, y + 0.002,
                  lx + c0 * POOL_POCKET_MOUTH, lz + s0 * POOL_POCKET_MOUTH, y + 0.002, POOL_C_POCKET_RIM);
            quadL(lx, lz, y + 0.003, lx + c0 * POOL_POCKET_VIS, lz + s0 * POOL_POCKET_VIS, y + 0.003,
                  lx + c1 * POOL_POCKET_VIS, lz + s1 * POOL_POCKET_VIS, y + 0.003,
                  lx + c1 * POOL_POCKET_VIS, lz + s1 * POOL_POCKET_VIS, y + 0.003, hole);
        }
    }

    void drawCushions(double bedY, double railY) {
        double gap = POOL_POCKET_MOUTH * 1.05;
        double halfL = POOL_PL / 2.0;
        int color = POOL_C_CUSHION;
        int side = mgShade(POOL_C_CUSHION, 0.8);
        for (int i = 0; i < 2; i++) {
            double a = i == 0 ? gap : halfL + gap;
            double b = i == 0 ? halfL - gap : POOL_PL - gap;
            if (b <= a) continue;
            quadL(a, 0.0, bedY, b, 0.0, bedY, b, -POOL_CUSH, railY, a, -POOL_CUSH, railY, color);
            quadL(a, POOL_PW, bedY, b, POOL_PW, bedY, b, POOL_PW + POOL_CUSH, railY, a, POOL_PW + POOL_CUSH, railY, color);
            for (int e = 0; e < 2; e++) {
                double x = e == 0 ? a : b;
                quadL(x, 0.0, bedY, x, -POOL_CUSH, railY, x, -POOL_CUSH, bedY, x, 0.0, bedY, side);
                quadL(x, POOL_PW, bedY, x, POOL_PW + POOL_CUSH, railY, x, POOL_PW + POOL_CUSH, bedY, x, POOL_PW, bedY, side);
            }
        }
        if (POOL_PW - gap > gap) {
            quadL(0.0, gap, bedY, 0.0, POOL_PW - gap, bedY, -POOL_CUSH, POOL_PW - gap, railY, -POOL_CUSH, gap, railY, color);
            quadL(POOL_PL, gap, bedY, POOL_PL, POOL_PW - gap, bedY, POOL_PL + POOL_CUSH, POOL_PW - gap, railY, POOL_PL + POOL_CUSH, gap, railY, color);
        }
    }

    void drawSights(double railY) {
        double mid = POOL_CUSH + POOL_RAIL / 2.0;
        double s = 0.022;
        for (int i = 1; i < 8; i++) {
            if (i == 4) continue;
            double x = POOL_PL * i / 8.0;
            flatRect(x - s, -mid - s, x + s, -mid + s, railY + 0.001, POOL_C_SIGHT);
            flatRect(x - s, POOL_PW + mid - s, x + s, POOL_PW + mid + s, railY + 0.001, POOL_C_SIGHT);
        }
        for (int i = 1; i < 4; i++) {
            double z = POOL_PW * i / 4.0;
            flatRect(-mid - s, z - s, -mid + s, z + s, railY + 0.001, POOL_C_SIGHT);
            flatRect(POOL_PL + mid - s, z - s, POOL_PL + mid + s, z + s, railY + 0.001, POOL_C_SIGHT);
        }
    }

    void drawTable() {
        double bedY = topY;
        double railY = topY + POOL_RAIL_TOP;
        double outer = POOL_CUSH + POOL_RAIL;
        double botY = railY - POOL_APRON_DROP;

        quadL(-outer, -outer, railY, POOL_PL + outer, -outer, railY, POOL_PL + outer, -outer, botY, -outer, -outer, botY, mgShade(POOL_C_APRON, 1.06));
        quadL(-outer, POOL_PW + outer, railY, POOL_PL + outer, POOL_PW + outer, railY, POOL_PL + outer, POOL_PW + outer, botY, -outer, POOL_PW + outer, botY, mgShade(POOL_C_APRON, 0.74));
        quadL(-outer, -outer, railY, -outer, POOL_PW + outer, railY, -outer, POOL_PW + outer, botY, -outer, -outer, botY, mgShade(POOL_C_APRON, 0.88));
        quadL(POOL_PL + outer, -outer, railY, POOL_PL + outer, POOL_PW + outer, railY, POOL_PL + outer, POOL_PW + outer, botY, POOL_PL + outer, -outer, botY, mgShade(POOL_C_APRON, 0.88));

        flatRect(-outer, -outer, POOL_PL + outer, -POOL_CUSH, railY, POOL_C_RAIL);
        flatRect(-outer, POOL_PW + POOL_CUSH, POOL_PL + outer, POOL_PW + outer, railY, POOL_C_RAIL);
        flatRect(-outer, -POOL_CUSH, -POOL_CUSH, POOL_PW + POOL_CUSH, railY, POOL_C_RAIL);
        flatRect(POOL_PL + POOL_CUSH, -POOL_CUSH, POOL_PL + outer, POOL_PW + POOL_CUSH, railY, POOL_C_RAIL);

        flatRect(-POOL_CUSH, -POOL_CUSH, POOL_PL + POOL_CUSH, POOL_PW + POOL_CUSH, bedY, mgShade(POOL_C_CUSHION, 0.9));
        flatRect(0.0, 0.0, POOL_PL, POOL_PW, bedY + 0.001, POOL_C_BED);

        drawCushions(bedY, railY);

        flatRect(POOL_PL * 0.25 - 0.008, 0.0, POOL_PL * 0.25 + 0.008, POOL_PW, bedY + 0.0015, mgArgb(140, 255, 255, 255));

        for (int p = 0; p < 6; p++) pocket(pocketX[p], pocketZ[p], bedY);

        drawSights(railY);
    }

    void drawAim() {
        double y = topY + POOL_R;
        if (ballInHand) {
            if (aimValid) {
                double lx = mgMax(POOL_R, mgMin(POOL_PL - POOL_R, aimX));
                double lz = mgMax(POOL_R, mgMin(POOL_PW - POOL_R, aimZ));
                ringL(lx, lz, POOL_R, y, 0.006, mgArgb(170, 255, 255, 255));
            }
            return;
        }
        if (!settings::getBool(sAim) || !aimValid || !balls[0].active || !ballsStopped()) return;

        PoolBall@ cue = balls[0];
        double dx = aimX - cue.x;
        double dz = aimZ - cue.z;
        double d = mgSqrt(dx * dx + dz * dz);
        if (d <= 0.02) return;

        double ex, ez;
        int hit;
        predict(cue.x, cue.z, dx / d, dz / d, ex, ez, hit);

        ribbonL(cue.x, cue.z, ex, ez, y, 0.006, mgArgb(190, 255, 255, 255));
        ringL(ex, ez, POOL_R, y, 0.006, mgArgb(150, 255, 255, 255));

        if (hit >= 0) {
            PoolBall@ c = balls[hit];
            double ox = c.x - ex;
            double oz = c.z - ez;
            double od = mgSqrt(ox * ox + oz * oz);
            if (od > 1e-4) {
                ribbonL(c.x, c.z, c.x + ox / od * 0.5, c.z + oz / od * 0.5, y, 0.006, mgArgb(217, 255, 217, 51));
            }
        }
    }

    void drawBalls(double pt) {
        for (uint i = 0; i < balls.length(); i++) {
            PoolBall@ b = balls[i];
            if (!b.active) continue;
            double ix = b.prevX + (b.x - b.prevX) * pt;
            double iz = b.prevZ + (b.z - b.prevZ) * pt;
            gl::push();
            gl::translate(wx(ix, iz) - vx, topY + POOL_R - vy, wz(ix, iz) - vz);
            mesh.draw(POOL_R, b.color, b.striped, true, b.number == 0);
            gl::pop();
        }
    }

    void onRender3D() {
        if (!placed || !player::inWorld()) return;
        vx = render::camX();
        vy = render::camY();
        vz = render::camZ();
        updateAim(vx, vy, vz);
        double pt = partial();

        gl::push();
        gl::disableTexture();
        gl::disableCull();
        gl::startBlend();
        gl::enableDepth();

        drawTable();
        drawAim();
        drawBalls(pt);

        gl::endBlend();
        gl::enableCull();
        gl::enableTexture();
        gl::resetColor();
        gl::pop();
    }

    void onRender2D() {
        if (!placed || !player::inWorld()) return;
        double sw = render::screenWidth();
        double sh = render::screenHeight();
        int accent = color::theme();

        render::text("8-Ball Potted: " + pots + "  Shots: " + shots, 4.0f, 4.0f, accent);

        string status;
        if (ballInHand) status = "Ball in hand - aim at the table and right-click to place";
        else if (client::time() < messageUntil) status = message;
        else if (charging) status = "Right-click again to shoot";
        else status = "Aim at the table and right-click to start charging";
        render::text(status, float(sw * 0.5 - render::textWidth(status) * 0.5), 16.0f, mgRgb(255, 255, 255));

        if (charging && power > 0.0) {
            double barW = 90.0;
            double x = sw * 0.5 - barW * 0.5;
            double y = sh * 0.5 + 14.0;
            double fill = barW * (power / POOL_MAXV);
            render::rect(x - 1.0, y - 1.0, x + barW + 1.0, y + 6.0, mgArgb(160, 0, 0, 0));
            render::rect(x, y, x + fill, y + 5.0, accent);
            string pct = int(power / POOL_MAXV * 100.0) + "%";
            render::text(pct, float(sw * 0.5 - render::textWidth(pct) * 0.5), float(y - 10.0), mgRgb(255, 255, 255));
        }
    }
}
