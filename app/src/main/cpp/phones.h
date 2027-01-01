#pragma once
#include <pocketsphinx.h>
#include <stdint.h>
#include <string.h>
#include <string>
#include <vector>

/** Kembalikan triplet (frameAwal, frameAkhir, jenis) per 10 ms. jenis: 1 = F/V, 2 = M. */
inline std::vector<int> findPhones(const std::string& dir, const int16_t* pcm, size_t n) {
    std::vector<int> found;
    ps_config_t* config = ps_config_init(nullptr);
    ps_config_set_str(config, "hmm", dir.c_str());
    ps_config_set_str(config, "allphone", (dir + "/en-us-phone.lm.bin").c_str());
    ps_config_set_str(config, "loglevel", "FATAL");
    ps_config_set_float(config, "lw", 2.0);
    ps_config_set_float(config, "beam", 1e-20);
    ps_config_set_float(config, "pbeam", 1e-20);
    ps_decoder_t* ps = ps_init(config);
    if (ps != nullptr) {
        ps_start_utt(ps);
        ps_process_raw(ps, pcm, n, 0, 1);
        ps_end_utt(ps);
        for (ps_seg_t* seg = ps_seg_iter(ps); seg != nullptr; seg = ps_seg_next(seg)) {
            const char* word = ps_seg_word(seg);
            const int kind = (!strcmp(word, "F") || !strcmp(word, "V")) ? 1 : !strcmp(word, "M") ? 2 : 0;
            if (kind == 0) continue;
            int start = 0, end = 0;
            ps_seg_frames(seg, &start, &end);
            found.push_back(start);
            found.push_back(end);
            found.push_back(kind);
        }
        ps_free(ps);
    }
    ps_config_free(config);
    return found;
}
