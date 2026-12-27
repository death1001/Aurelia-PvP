#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
out vec3 worldRay;
void main(){
    worldRay = Position;
    vec4 clip = ProjMat * ModelViewMat * vec4(Position*40.0,1.0);
    gl_Position=clip.xyww;
}
