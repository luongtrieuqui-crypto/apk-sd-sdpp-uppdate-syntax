cmake_minimum_required(VERSION 3.22.1)

project("project_mini")

add_library(
  project_mini
  SHARED
  project_mini/jni_bridge.c
  project_mini/bus.c
  project_mini/Bin_Trash.c
  project_mini/Connection.c
  project_mini/Document.c
  project_mini/Draft.c
  project_mini/Source.c
  project_mini/Code.c
  project_mini/Environment.c
  project_mini/Run.c
  project_mini/Save.c
)

target_include_directories(project_mini PRIVATE project_mini)
