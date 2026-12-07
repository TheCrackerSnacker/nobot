from google.protobuf.internal import containers as _containers
from google.protobuf import descriptor as _descriptor
from google.protobuf import message as _message
from collections.abc import Iterable as _Iterable, Mapping as _Mapping
from typing import ClassVar as _ClassVar, Optional as _Optional, Union as _Union

DESCRIPTOR: _descriptor.FileDescriptor

class MotorVoltage(_message.Message):
    __slots__ = ("name", "volts")
    NAME_FIELD_NUMBER: _ClassVar[int]
    VOLTS_FIELD_NUMBER: _ClassVar[int]
    name: str
    volts: float
    def __init__(self, name: _Optional[str] = ..., volts: _Optional[float] = ...) -> None: ...

class Command(_message.Message):
    __slots__ = ("schema_version", "session_id", "sequence", "motors", "client_time")
    SCHEMA_VERSION_FIELD_NUMBER: _ClassVar[int]
    SESSION_ID_FIELD_NUMBER: _ClassVar[int]
    SEQUENCE_FIELD_NUMBER: _ClassVar[int]
    MOTORS_FIELD_NUMBER: _ClassVar[int]
    CLIENT_TIME_FIELD_NUMBER: _ClassVar[int]
    schema_version: int
    session_id: str
    sequence: int
    motors: _containers.RepeatedCompositeFieldContainer[MotorVoltage]
    client_time: float
    def __init__(self, schema_version: _Optional[int] = ..., session_id: _Optional[str] = ..., sequence: _Optional[int] = ..., motors: _Optional[_Iterable[_Union[MotorVoltage, _Mapping]]] = ..., client_time: _Optional[float] = ...) -> None: ...

class MotorState(_message.Message):
    __slots__ = ("name", "volts", "torque", "current", "position", "velocity")
    NAME_FIELD_NUMBER: _ClassVar[int]
    VOLTS_FIELD_NUMBER: _ClassVar[int]
    TORQUE_FIELD_NUMBER: _ClassVar[int]
    CURRENT_FIELD_NUMBER: _ClassVar[int]
    POSITION_FIELD_NUMBER: _ClassVar[int]
    VELOCITY_FIELD_NUMBER: _ClassVar[int]
    name: str
    volts: float
    torque: float
    current: float
    position: float
    velocity: float
    def __init__(self, name: _Optional[str] = ..., volts: _Optional[float] = ..., torque: _Optional[float] = ..., current: _Optional[float] = ..., position: _Optional[float] = ..., velocity: _Optional[float] = ...) -> None: ...

class StateSnapshot(_message.Message):
    __slots__ = ("schema_version", "session_id", "generation", "sequence", "sim_time", "paused", "motors", "x", "y", "z", "yaw")
    SCHEMA_VERSION_FIELD_NUMBER: _ClassVar[int]
    SESSION_ID_FIELD_NUMBER: _ClassVar[int]
    GENERATION_FIELD_NUMBER: _ClassVar[int]
    SEQUENCE_FIELD_NUMBER: _ClassVar[int]
    SIM_TIME_FIELD_NUMBER: _ClassVar[int]
    PAUSED_FIELD_NUMBER: _ClassVar[int]
    MOTORS_FIELD_NUMBER: _ClassVar[int]
    X_FIELD_NUMBER: _ClassVar[int]
    Y_FIELD_NUMBER: _ClassVar[int]
    Z_FIELD_NUMBER: _ClassVar[int]
    YAW_FIELD_NUMBER: _ClassVar[int]
    schema_version: int
    session_id: str
    generation: int
    sequence: int
    sim_time: float
    paused: bool
    motors: _containers.RepeatedCompositeFieldContainer[MotorState]
    x: float
    y: float
    z: float
    yaw: float
    def __init__(self, schema_version: _Optional[int] = ..., session_id: _Optional[str] = ..., generation: _Optional[int] = ..., sequence: _Optional[int] = ..., sim_time: _Optional[float] = ..., paused: _Optional[bool] = ..., motors: _Optional[_Iterable[_Union[MotorState, _Mapping]]] = ..., x: _Optional[float] = ..., y: _Optional[float] = ..., z: _Optional[float] = ..., yaw: _Optional[float] = ...) -> None: ...
