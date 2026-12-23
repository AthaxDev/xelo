#pragma once
#include <algorithm>
#include <array>
#include <cmath>
#include <string_view>

namespace autobridge::logic {
struct Pos {
    int x, y, z;
    bool operator==(const Pos&) const = default;
};
struct Support { Pos position; unsigned char face; };

inline std::array<Support, 6> supports(Pos p) {
    return {Support{{p.x, p.y - 1, p.z}, 1},
            Support{{p.x - 1, p.y, p.z}, 5}, Support{{p.x + 1, p.y, p.z}, 4},
            Support{{p.x, p.y, p.z - 1}, 3}, Support{{p.x, p.y, p.z + 1}, 2},
            Support{{p.x, p.y + 1, p.z}, 0}};
}
}
