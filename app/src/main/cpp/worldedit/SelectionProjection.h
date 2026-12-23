#pragma once
#include <algorithm>
#include <array>
#include <cmath>
namespace weprojection {
using Point=std::array<float,4>;
using Matrix=std::array<float,16>;
inline Point transform(const Matrix& m,const Point& p) {
    Point r{};
    for(int row=0;row<4;++row) for(int col=0;col<4;++col) r[row]+=m[col*4+row]*p[col];
    return r;
}
// Clip in homogeneous coordinates before dividing by w. Crossing the eye plane
// must not turn a short offscreen edge into a line across the whole viewport.
inline bool line(Point a,Point b,float signY,float* out) {
    for(auto v:a)if(!std::isfinite(v))return false;
    for(auto v:b)if(!std::isfinite(v))return false;
    float lo=0,hi=1;
    auto plane=[&](float u,float v){
        if(u<0 && v<0)return false;
        if(u<0)lo=std::max(lo,u/(u-v));
        if(v<0)hi=std::min(hi,u/(u-v));
        return lo<=hi;
    };
    if(!plane(a[3]-.01f,b[3]-.01f))return false;
    for(int i=0;i<2;++i)
        if(!plane(a[3]+a[i],b[3]+b[i]) || !plane(a[3]-a[i],b[3]-b[i]))return false;
    for(float t:{lo,hi}){
        const float w=std::lerp(a[3],b[3],t);
        if(w<=0)return false;
        *out++=.5f+.5f*std::lerp(a[0],b[0],t)/w;
        *out++=.5f+.5f*signY*std::lerp(a[1],b[1],t)/w;
    }
    return true;
}
}
