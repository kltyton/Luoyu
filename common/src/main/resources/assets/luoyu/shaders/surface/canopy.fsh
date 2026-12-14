#version 330
#moj_import <luoyu:surface/block_rain_view.glsl>
uniform sampler2D CanopyColor;
uniform sampler2D CanopyNormal;
in vec3 position;
in vec3 radial;
in vec2 uv;
flat in float wet;
flat in float part;
flat in float opening;
out vec4 fragColor;

void main() {
    vec3 dx=dFdx(position), dy=dFdy(position);
    vec2 sx=dFdx(uv), sy=dFdy(uv);
    vec3 v=normalize(RainEye.xyz-position);
    vec3 n=normalize(cross(dx,dy));
    if(dot(n,v)<0.0) n=-n;
    vec4 pigment=texture(CanopyColor,uv);
    vec3 albedo=pigment.rgb;
    float alpha=1.0;
    vec3 sun=normalize(vec3(0.41,0.82,-0.39));
    vec3 h=normalize(sun+v);
    float sky=0.42+0.58*RainLighting.x;
    bool film=part<0.5, paper=abs(part-1.0)<0.5;
    vec3 color;
    if(film || paper) {
        vec3 bend=texture(CanopyNormal,uv).rgb*2.0-1.0;
        vec3 t=dx*sy.y-dy*sx.y;
        vec3 b=dy*sx.x-dx*sy.x;
        float direction=sign(sx.x*sy.y-sx.y*sy.x);
        if(film) {
            vec3 dome=normalize(vec3(radial.x,1.04*sqrt(max(0.05,1.0-1.37*dot(radial.xz,radial.xz))),radial.z));
            n=normalize(mix(n,sign(dot(n,dome))*dome,0.14*opening));
        }
        n=normalize(n+(t*bend.x+b*bend.y)*direction/max(1e-9,max(length(t),length(b))));
        vec3 r=reflect(-v,n);
        float fresnel=pow(max(0.0,1.0-abs(dot(n,v))),4.0);
        float softLight=0.60+0.39*abs(dot(n,sun));
        if(film) {
            float reflectedSky = smoothstep(-0.12,0.72,r.y);
            float broad = pow(max(0.0,dot(r,normalize(vec3(-0.72,0.64,0.31)))),15.0);
            float glint = pow(max(0.0,dot(r,sun)),83.0);
            float folded = min(0.62,2.6*length(bend.xy));
            alpha=clamp(pigment.a + 0.38*fresnel + 0.10*reflectedSky*folded
                      + 0.22*broad + 0.36*glint,0.0,0.88);
            color=albedo*mix(0.24,0.88,reflectedSky) + vec3(0.83,0.93,1.0)*
                    (0.39*broad + 0.30*fresnel + glint);
        } else {
            float grain=clamp(0.47+2.65*(bend.x+bend.y),0.0,1.0);
            float damp=wet*(0.24+0.48*grain);
            float back = 1.0-smoothstep(-0.17,0.17,v.y);
            float thickness = length(uv-0.5)*2.15;
            float transmitted = (1.0-thickness*0.56)*back*opening;
            color=albedo*(softLight+vec3(0.40,0.25,0.08)*transmitted)
                    *mix(vec3(1),vec3(0.89,0.76,0.62),damp)
                    +vec3(1,0.89,0.73)*(0.035+0.19*damp)*pow(abs(dot(n,h)),24.0+20.0*damp);
        }
    } else {
        float metal=part<2.5 ? 1.0 : 0.0;
        color=albedo*(0.47+0.52*abs(dot(n,sun)))+vec3(1,0.95,0.84)*
              (0.14+metal*0.62)*pow(abs(dot(n,h)),26.0+42.0*metal);
    }
    color*=sky;
    if(RainLighting.y>0.5) color=pow(max(vec3(0),color),vec3(2.2));
    fragColor=vec4(color*alpha,alpha);
}
