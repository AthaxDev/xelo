// Included next to the native selection and rendering code in Xray.cpp.
namespace we {
using Clock = std::chrono::steady_clock;
using Start = bool(*)(void*, const BlockPos*, unsigned char, bool*);
using Place = bool(*)(void*, const BlockPos*, unsigned char, unsigned);
using Continue = bool(*)(void*, const BlockPos*, unsigned char, const Vec3*, bool*);
using Stop = void(*)(void*, const BlockPos*);
std::atomic_bool on{}, installed{}, reset{};
std::atomic<int> request{};
std::mutex statusLock;
std::string statusText = "월드 연결 대기";
void report(std::string s) { std::lock_guard lock(statusLock); statusText = std::move(s); }
std::string status() { std::lock_guard lock(statusLock); return statusText; }
struct Job {
    enum Phase { Idle, Search, Mining, Confirm } phase = Idle;
    bool remove = false;
    std::deque<BlockPos> cells;
    BlockPos target{};
    unsigned char face = 1;
    std::string material;
    Clock::time_point deadline{};
    int changed = 0, already = 0;
};
Job job;
void* owner = nullptr;
void* lastMode = nullptr;
void* lastDimension = nullptr;
uint32_t lastEntity = 0;
template<class T> T slot(void* obj, size_t index) {
    if (!pladdr::readable(obj, 8)) return nullptr;
    auto vt = *static_cast<void***>(obj);
    if (!pladdr::readable(vt, (index+1)*8) || !pladdr::inModule(vt[index])) return nullptr;
    return reinterpret_cast<T>(vt[index]);
}
bool localMode(void* mode) {
    auto* p = g_localPlayerPtr.load();
    return on && p && pladdr::readable(mode,16) && static_cast<void**>(mode)[1] == p;
}
std::string heldName(void* p, bool requireBlock = false) {
    auto get = slot<void*(*)(void*)>(p,78);
    auto* s = get ? get(p) : nullptr;
    if (!pladdr::readable(s,152) || !ReadMem<unsigned char>(s,34) || !ReadMem<unsigned char>(s,35)) return {};
    auto counter=ReadMem<void*>(s,8);
    if(!pladdr::readable(counter,8))return {};
    auto item=ReadMem<void*>(counter,0);
    if(!pladdr::readable(item,336))return {};
    auto type=ReadMem<void*>(item,328);
    if(requireBlock && !type)return {};
    std::string name;
    if(type){
        // BlockType NameInfo full identifier, the same name used for world blocks.
        if(!pladdr::readable(type,256)) return {};
        auto hashed=static_cast<const char*>(type)+208;
        auto kind=ReadMem<uint32_t>(hashed,32);
        std::string_view view;
        if(kind==0)view=*reinterpret_cast<const std::string*>(hashed+8);
        else if(kind==1)view=*reinterpret_cast<const std::string_view*>(hashed+8);
        else return {};
        if(view.empty()||view.size()>128||!pladdr::readable(view.data(),view.size()))return {};
        name.assign(view);
    }else name=reinterpret_cast<std::string(*)(void*)>(g_libraryBase+0xFFEA178)(s);
    if(name.empty()||name.size()>128||name.find_first_not_of("abcdefghijklmnopqrstuvwxyz0123456789_:.-")!=std::string::npos)return {};
    return name.find(':')==std::string::npos?"minecraft:"+name:name;
}
bool command(void* p, const std::string& cmd) {
    if (!pladdr::readable(p,2016)) return false;
    void* sender = ReadMem<void*>(p,2008);
    auto send = slot<void(*)(void*,void*)>(sender,3);
    if (!send) return false;
    auto packet = reinterpret_cast<CreatePacketFunction>(g_libraryBase+0xC343BB0)(77);
    if (!packet) return false;
    // Factory initializes a player-origin CommandRequest with its ordinary defaults.
    *reinterpret_cast<std::string*>(static_cast<char*>(packet.get())+48) = cmd;
    send(sender,packet.get());
    return true;
}
void compass(void* p, BlockPos b) {
    auto dim=ReadMem<void*>(p,480);
    auto region=slot<void*(*)(void*)>(dim,14);
    auto* source=region?region(dim):nullptr;
    if (!source || !g_isSolidBlockingBlock) return;
    for (int n=1;n<=6;++n) {
        BlockPos feet{b.x,b.y+n,b.z}, head{b.x,b.y+n+1,b.z}, floor{b.x,b.y+n-1,b.z};
        if (!IsSolidAt(source,floor) || IsSolidAt(source,feet) || IsSolidAt(source,head)) continue;
        char cmd[128];
        snprintf(cmd,sizeof(cmd),"/tp @s %.1f %d %.1f true", b.x+.5,feet.y,b.z+.5);
        report(command(p,cmd) ? "텔레포트 요청 전송 · 채팅에서 서버 응답을 확인하세요" : "텔레포트 명령을 전송하지 못했습니다");
        return;
    }
    report("위에 설 수 있는 공간이 없습니다");
}
template<int N> Start originalMine = nullptr;
template<int N> Place originalPlace = nullptr;
template<int N> bool mineHook(void* mode,const BlockPos* pos,unsigned char face,bool* done) {
    if (localMode(mode) && pos && heldName(static_cast<void**>(mode)[1])=="minecraft:wooden_axe") {
        SetWePos(1,*pos); if(done)*done=false; report("첫 번째 지점 선택"); return false;
    }
    return originalMine<N>(mode,pos,face,done);
}
template<int N> bool placeHook(void* mode,const BlockPos* pos,unsigned char face,unsigned hand) {
    if (localMode(mode) && pos && hand==0) {
        void* player = static_cast<void**>(mode)[1];
        auto name = heldName(player);
        if (name=="minecraft:wooden_axe") { SetWePos(2,*pos); report("두 번째 지점 선택"); return false; }
        if (name=="minecraft:compass") { compass(player,*pos); return false; }
    }
    return originalPlace<N>(mode,pos,face,hand);
}
template<class T> bool hook(uintptr_t rva,T detour,T& original) {
    return installHook(rva, detour, original);
}
bool install() {
    g_isSolidBlockingBlock = reinterpret_cast<BlockSourceIsSolidBlockingFunction>(g_libraryBase+0xFCA1BF8);
    return hook(0xF99C8EC,mineHook<0>,originalMine<0>) && hook(0xF9A0B34,mineHook<1>,originalMine<1>) &&
           hook(0xF99DB40,placeHook<0>,originalPlace<0>) && hook(0xF9A0CDC,placeHook<1>,originalPlace<1>);
}
std::string nameAt(void* source,const BlockPos& p) {
    auto* b=g_getBlock(source,&p,0);
    if (!pladdr::readable(b,112)) return {};
    auto* name=GetBlockFullName(b);
    return name ? *name : std::string{};
}
bool isAir(std::string_view n) {return n=="minecraft:air" || n=="minecraft:cave_air" || n=="minecraft:void_air";}
void stopMining(void* mode) {
    if (job.phase==Job::Mining) if (auto stop=slot<Stop>(mode,5)) stop(mode,&job.target);
}
void finish(std::string reason) {
    report(std::move(reason)+" · 변경 확인 "+std::to_string(job.changed)+" · 건너뜀 "+std::to_string(job.already)+" · 남음 "+std::to_string(job.cells.size()+(job.phase==Job::Confirm || job.phase==Job::Mining)));
    job=Job{};
}
void begin(void* p,bool remove) {
    BlockPos lo{},hi{}; int64_t vol=0;
    if (!GetSelectionBounds(lo,hi,vol)) {report("나무도끼로 두 지점을 선택하세요"); return;}
    if(vol<1 || vol>FILL_MAX_VOLUME){report("한 번에 최대 32,768블록까지 선택하세요"); return;}
    auto material=remove?std::string("minecraft:air"):heldName(p,true);
    if(!remove && material.empty()){report("돌·흙·판자 같은 건축 블록을 손에 드세요");return;}
    if(worldEditHost(p)){
        std::string cmd="/fill "+std::to_string(lo.x)+" "+std::to_string(lo.y)+" "+std::to_string(lo.z)+" "+
            std::to_string(hi.x)+" "+std::to_string(hi.y)+" "+std::to_string(hi.z)+" "+material;
        report(command(p,cmd)?"호스트 /fill 요청 전송 · 채팅에서 결과를 확인하세요":"명령 전송 실패");return;
    }
    job=Job{}; job.remove=remove; job.material=material;
    for(int y=lo.y;y<=hi.y;++y) for(int z=lo.z;z<=hi.z;++z) for(int x=lo.x;x<=hi.x;++x) job.cells.push_back({x,y,z});
    job.phase=Job::Search; report("LAN 편집 시작 · 선택 영역 가까이 이동하세요");
}
void step(void* p,void* mode,void* source) {
    auto now=Clock::now();
    Vec3 eye{}; if(!GetLocalPlayerPos(eye))return;
    auto reachable=[&](const BlockPos& b){return std::hypot(b.x+.5-eye.x,b.y+.5-eye.y,b.z+.5-eye.z)<=4.5;};
    if(job.phase==Job::Mining || job.phase==Job::Confirm){
        auto n=nameAt(source,job.target);
        bool done=job.remove?isAir(n):n==job.material;
        if(done){stopMining(mode);++job.changed;job.phase=Job::Search;return;}
        if(now>=job.deadline || !reachable(job.target)){stopMining(mode);finish("중단 · 거리 또는 작업 결과를 확인하세요");return;}
        if(job.phase==Job::Mining){
            bool mined=false; auto next=slot<Continue>(mode,4);
            if(!next || !next(mode,&job.target,job.face,&eye,&mined) || mined){
                stopMining(mode);job.phase=Job::Confirm;job.deadline=now+std::chrono::seconds(2);
            }
        }
        return;
    }
    if(job.cells.empty()){finish("편집 완료");return;}
    if(!job.remove && heldName(p)!=job.material){report("보충 대기 · "+job.material+" 블록을 손에 드세요");return;}
    size_t budget=std::min<size_t>(32,job.cells.size());
    for(size_t i=0;i<budget;++i){
        auto b=job.cells.front();job.cells.pop_front();
        if(!reachable(b)){job.cells.push_back(b);continue;}
        auto n=nameAt(source,b);
        if(n.empty()){job.cells.push_back(b);continue;}
        if(job.remove?isAir(n):!isAir(n)){++job.already;continue;}
        job.target=b;job.deadline=now+std::chrono::seconds(2);
        if(job.remove){
            if(heldName(p)=="minecraft:wooden_axe"){job.cells.push_front(b);report("채굴 도구를 선택하세요 · 나무도끼는 지점 선택용입니다");return;}
            // Pick an exposed face, not a face inside another block.
            bool exposed=false;
            for(auto s:autobridge::logic::supports({b.x,b.y,b.z})){
                BlockPos near{s.position.x,s.position.y,s.position.z};
                if(isAir(nameAt(source,near))){job.face=s.face^1;exposed=true;break;}
            }
            if(!exposed){job.cells.push_back(b);continue;}
            bool mined=false;auto start=slot<Start>(mode,2);
            job.phase=Job::Mining;
            if(!start || !start(mode,&b,job.face,&mined) || mined){
                stopMining(mode);job.phase=Job::Confirm;
            }else job.deadline=now+std::chrono::seconds(60);
        }else{
            bool found=false;
            for(auto s:autobridge::logic::supports({b.x,b.y,b.z})){
                BlockPos support{s.position.x,s.position.y,s.position.z};
                if(!reachable(support)||!IsSolidAt(source,support))continue;
                auto place=slot<Place>(mode,6);auto stop=slot<void(*)(void*)>(mode,9);
                if(!place||!stop){job.cells.push_front(b);finish("설치 함수를 사용할 수 없습니다");return;}
                bool accepted=place(mode,&support,s.face,0);stop(mode);
                if(!accepted){job.cells.push_front(b);finish("설치 거부 · 공간과 권한을 확인하세요");return;}
                found=true;break;
            }
            if(!found){job.cells.push_back(b);continue;}
            job.phase=Job::Confirm;
        }
        report("편집 중 · 변경 확인 "+std::to_string(job.changed)+" · 남음 "+std::to_string(job.cells.size()+1));return;
    }
    if(!job.cells.empty())report("대기 · 영역에 접근하거나 연결할 블록 면을 확보하세요");
}
void tick(void* p) {
    if(!installed.load())return;
    if(!on && !reset.load())return;
    if(!pladdr::readable(p,2624))return;
    auto mode=ReadMem<void*>(p,2592),dim=ReadMem<void*>(p,480);
    auto entity=ReadMem<uint32_t>(p,24);
    bool same=owner==p && lastMode==mode && lastDimension==dim && entity==lastEntity;
    if(reset.exchange(false)||!same){
        if(same && pladdr::readable(mode,16))stopMining(mode);
        job=Job{};request=0;owner=p;lastMode=mode;lastDimension=dim;lastEntity=entity;
        std::lock_guard lock(g_weMutex);g_weHasPos1=g_weHasPos2=false;
        report("나무도끼로 채굴하면 지점 1, 사용하면 지점 2를 선택합니다");
    }
    if(!on || !localMode(mode) || !pladdr::readable(dim,216))return;
    auto vt=ReadMem<uintptr_t>(mode,0);
    if(vt!=g_libraryBase+0x13E1ECA0 && vt!=g_libraryBase+0x13E1EDD0)return;
    auto region=slot<void*(*)(void*)>(dim,14);
    auto source=region?region(dim):nullptr;if(!pladdr::readable(source,8))return;
    int action=request.exchange(0);
    if(action==3){stopMining(mode);finish("취소");return;}
    if(action && job.phase==Job::Idle)begin(p,action==2);
    if(job.phase!=Job::Idle){
        step(p,mode,source);
    }
}
}
