package com.distributed_lovable.common_lib.enums;


public enum ChatEventType {
    THOUGHT,        //"Thought for 2s"
    MESSAGE,        //Standard conversation messages
    FILE_EDIT,      //Code generation <file>
    TOOL_LOG        //"Reading file..."
}
