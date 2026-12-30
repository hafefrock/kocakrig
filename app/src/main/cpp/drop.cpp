// Balok dan bola jatuh (Box2D). Disimulasikan ulang dari awal siklus setiap
// frame agar pratinjau, scrub, dan ekspor identik.
#include <box2d/box2d.h>
#include <jni.h>

#include <algorithm>
#include <cmath>

namespace {
constexpr int kCount = 14;
constexpr float kStep = 1.0f / 60.0f;
constexpr float kCycle = 6.0f;
}  // namespace

// out: x, y (satuan lebar = 1000), sudut radian; per benda.
extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_DropPhysics_simulate(JNIEnv *env, jobject, jfloat time, jfloat height,
                                          jfloatArray out) {
    if (env->GetArrayLength(out) < kCount * 3 || height <= 0.0f) return;
    const float floorY = height / 100.0f;
    b2World world(b2Vec2(0.0f, 14.0f));
    b2BodyDef staticDef;
    b2Body *ground = world.CreateBody(&staticDef);
    b2EdgeShape edge;
    edge.SetTwoSided(b2Vec2(0.0f, floorY), b2Vec2(10.0f, floorY));
    ground->CreateFixture(&edge, 0.0f);
    edge.SetTwoSided(b2Vec2(0.0f, -40.0f), b2Vec2(0.0f, floorY));
    ground->CreateFixture(&edge, 0.0f);
    edge.SetTwoSided(b2Vec2(10.0f, -40.0f), b2Vec2(10.0f, floorY));
    ground->CreateFixture(&edge, 0.0f);

    b2Body *bodies[kCount];
    for (int i = 0; i < kCount; ++i) {
        b2BodyDef def;
        def.type = b2_dynamicBody;
        def.position.Set(0.8f + std::fmod(i * 3.7f, 8.4f), -0.8f - i * 1.3f);
        def.angle = i * 0.7f;
        def.angularVelocity = (i % 3 - 1) * 2.0f;
        bodies[i] = world.CreateBody(&def);
        b2FixtureDef fixture;
        fixture.density = 1.0f;
        fixture.restitution = 0.35f;
        fixture.friction = 0.4f;
        b2CircleShape circle;
        b2PolygonShape box;
        if (i % 2 == 0) {
            circle.m_radius = 0.35f;
            fixture.shape = &circle;
        } else {
            box.SetAsBox(0.34f, 0.34f);
            fixture.shape = &box;
        }
        bodies[i]->CreateFixture(&fixture);
    }

    const float local = std::fmod(std::max(0.0f, time), kCycle);
    const int steps = static_cast<int>(local / kStep);
    for (int s = 0; s < steps; ++s) world.Step(kStep, 6, 2);

    float result[kCount * 3];
    for (int i = 0; i < kCount; ++i) {
        result[i * 3] = bodies[i]->GetPosition().x * 100.0f;
        result[i * 3 + 1] = bodies[i]->GetPosition().y * 100.0f;
        result[i * 3 + 2] = bodies[i]->GetAngle();
    }
    env->SetFloatArrayRegion(out, 0, kCount * 3, result);
}
