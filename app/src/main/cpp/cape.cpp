// Rantai jubah disimulasikan dengan Box2D. Selalu dihitung ulang dari riwayat
// posisi bahu, sehingga pratinjau, scrub, dan ekspor hasilnya sama.
#include <box2d/box2d.h>
#include <jni.h>

#include <cmath>
#include <vector>

namespace {

constexpr int kLinks = 5;
constexpr float kLink = 0.55f;   // meter (1 m = 100 px rig)
constexpr float kStep = 1.0f / 30.0f;

// anchors: pasangan x,y bahu (px rig) per langkah, lama -> baru.
void simulate(const float *anchors, int steps, float time, float *out) {
    b2World world(b2Vec2(0.0f, 9.8f));  // y ke bawah, seperti canvas
    b2BodyDef rootDef;
    rootDef.type = b2_kinematicBody;
    rootDef.position.Set(anchors[0] / 100.0f, anchors[1] / 100.0f);
    b2Body *root = world.CreateBody(&rootDef);

    b2Body *links[kLinks];
    b2Body *prev = root;
    for (int i = 0; i < kLinks; ++i) {
        b2BodyDef def;
        def.type = b2_dynamicBody;
        def.position.Set(rootDef.position.x, rootDef.position.y + kLink * (i + 1));
        def.linearDamping = 1.6f;
        links[i] = world.CreateBody(&def);
        b2CircleShape shape;
        shape.m_radius = 0.1f;
        b2FixtureDef fixture;
        fixture.shape = &shape;
        fixture.density = 1.0f;
        fixture.filter.maskBits = 0;  // tanpa tumbukan
        links[i]->CreateFixture(&fixture);
        b2DistanceJointDef joint;
        joint.bodyA = prev;
        joint.bodyB = links[i];
        joint.length = joint.minLength = joint.maxLength = kLink;
        world.CreateJoint(&joint);
        prev = links[i];
    }

    for (int s = 0; s < steps; ++s) {
        const b2Vec2 target(anchors[s * 2] / 100.0f, anchors[s * 2 + 1] / 100.0f);
        root->SetLinearVelocity((1.0f / kStep) * (target - root->GetPosition()));
        const float t = time - (steps - 1 - s) * kStep;
        for (int i = 0; i < kLinks; ++i) {
            const float wind = (2.2f * std::sin(t * 2.1f - i * 0.8f) + std::sin(t * 5.3f - i)) * (i + 1) / kLinks;
            links[i]->ApplyForceToCenter(b2Vec2(wind * links[i]->GetMass() * 2.0f, 0.0f), true);
        }
        world.Step(kStep, 6, 3);
    }

    out[0] = root->GetPosition().x * 100.0f;
    out[1] = root->GetPosition().y * 100.0f;
    for (int i = 0; i < kLinks; ++i) {
        out[(i + 1) * 2] = links[i]->GetPosition().x * 100.0f;
        out[(i + 1) * 2 + 1] = links[i]->GetPosition().y * 100.0f;
    }
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_example_rig_CapePhysics_simulate(JNIEnv *env, jobject, jfloatArray anchors, jfloat time,
                                          jfloatArray out) {
    const jsize n = env->GetArrayLength(anchors);
    if (n < 2 || env->GetArrayLength(out) < (kLinks + 1) * 2) return;
    std::vector<float> in(n);
    env->GetFloatArrayRegion(anchors, 0, n, in.data());
    float result[(kLinks + 1) * 2];
    simulate(in.data(), n / 2, time, result);
    env->SetFloatArrayRegion(out, 0, (kLinks + 1) * 2, result);
}
