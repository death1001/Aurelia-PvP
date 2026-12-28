#version 150
in vec3 Position;
in vec4 Color;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 localPos;
out vec2 kind;
out float opacity;
out vec3 cameraOffset;
void main(){
    gl_Position=ProjMat*ModelViewMat*vec4(Position,1.);
    if(UV0.x>2.5)gl_Position.z=gl_Position.w*.999998;
    cameraOffset=Position;
    localPos=(Color.rgb-.5)*2.4;
    opacity=Color.a;
    kind=UV0;
}
