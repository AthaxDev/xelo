namespace selectionframe {
using namespace weprojection;
std::mutex mutex;
std::array<float,48> lines{};
int count=0;
int64_t stamp=0;
bool readTop(const unsigned char* stack,Matrix& m){
    if(!pladdr::readable(stack,48))return false;
    auto begin=ReadMem<uint64_t>(stack,32),size=ReadMem<uint64_t>(stack,40);
    if(!size||size>4096||begin>65536)return false;
    auto map=ReadMem<const uintptr_t*>(stack,8);
    auto index=begin+size-1;
    if(!map || !pladdr::readable(map,(index/64+1)*8))return false;
    auto* data=reinterpret_cast<const void*>(map[index/64]+(index%64)*64);
    if(!pladdr::readable(data,64))return false;
    memcpy(m.data(),data,64);
    return true;
}
void render(void* renderer,void* context,bool hasSelection,BlockPos a,BlockPos b) {
    if(!pladdr::readable(renderer,0x448)||!pladdr::readable(context,0x20))return;
    const auto player=ReadMem<const void*>(renderer,0x440);
    const auto camera=ReadMem<const unsigned char*>(context,0x18);
    if(!pladdr::readable(player,0x628)||!pladdr::readable(camera,0xD0))return;
    auto origin=ReadMem<Vec3>(player,0x61c);
    Matrix view,world,projection;
    if(!readTop(camera,view)||!readTop(camera+0x48,world)||!readTop(camera+0x90,projection))return;
    if (!hasSelection) return;
    std::array<Point,8> clip;
    for(int i=0;i<8;++i){
        Point v{float(i&1?std::max(a.x,b.x)+1:std::min(a.x,b.x))-origin.x,
                float(i&2?std::max(a.y,b.y)+1:std::min(a.y,b.y))-origin.y,
                float(i&4?std::max(a.z,b.z)+1:std::min(a.z,b.z))-origin.z,1};
        clip[i]=transform(projection,transform(view,transform(world,v)));
    }
    std::array<float,48> frame{}; int n=0;
    for(int i=0;i<8;++i)for(int axis:{1,2,4})
        if(!(i&axis) && line(clip[i],clip[i|axis],projection[5]<0?1:-1,frame.data()+n))n+=4;
    std::lock_guard lock(mutex);lines=frame;count=n;stamp=NowMs();
}
}
