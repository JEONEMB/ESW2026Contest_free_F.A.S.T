# F.A.S.T. | 자율주행 지게차 물류 자동화

화물의 치수와 하중 쏠림을 측정해 적재 위치를 정하고, 무인 지게차에 운반 작업을 배정하는 물류 자동화 프로토타입입니다. Jetson과 ESP32-S3를 연결해 지게차의 주행, 조향, 포크 승강을 제어합니다.

**담당 역할** — ESP32-S3 모터 제어 및 Jetson–ESP32 UART 연동

## 대표 시연

![실물 미니어처 지게차와 우측 상단의 Isaac Sim 디지털 트윈 시연](발표자료/forklift-digital-twin-demo.gif)

실물 미니어처 지게차 시연 영상의 우측 상단에 Isaac Sim 디지털 트윈 시뮬레이션 화면을 함께 담았습니다.

## 프로젝트 개요

**SSAFY 15기 공통 프로젝트 (2026.07.20–08.10, 6인 팀)**

**우수상 수상**

수작업으로 하던 화물 계측과 운반을 하나의 흐름으로 연결하는 것이 목표였습니다. 팀은 임베디드, ROS 2, 하드웨어, AI 비전, 웹 관제 및 백엔드, 디지털 트윈을 나눠 맡았습니다.

[팀 개발본 `develop`](https://github.com/bjs0306b/fast-autonomous-forklift/tree/develop)

## 내 역할과 기여

**전희창 (ESP32-S3 모터 제어 및 Jetson–ESP32 UART 연동)**

- **주행 및 조향 제어** — Jetson의 ROS 2 속도 명령을 CRC-16/CCITT-FALSE UART 프레임으로 변환했습니다. ESP32-S3에서 FreeRTOS 통신 태스크와 모터 태스크를 큐로 연결해 DC 구동 모터와 조향 서보를 제어했습니다. [커밋](https://github.com/bjs0306b/fast-autonomous-forklift/commit/1d8c36f9d7d566ec03d06a3b8aa43ff4f79d13eb)
- **포크 승강 제어** — UART에 상승, 하강, 정지 명령을 추가해 스텝모터를 연동했습니다. 명령 접수 응답(`ACK`)과 움직임 상태(`RUNNING`, `DONE`, `ERROR`)를 구분해 Jetson에서 완료 여부를 확인할 수 있게 했습니다. [커밋](https://github.com/bjs0306b/fast-autonomous-forklift/commit/4a7cae3497bc3bff8ed1e1810ff4508aeb6c1bf6)
- **포크 호밍 및 초기화** — 하한 리미트 스위치로 원점을 잡는 `HOME`과, 구동을 정지하고 조향을 중앙에 맞춘 뒤 호밍하는 `INITIALIZE`를 구현했습니다. [커밋](https://github.com/bjs0306b/fast-autonomous-forklift/commit/6f115d8fd97a51d19f2e9185c5a95e6cd233218b)

실물 차량으로 확인하기 어려운 다중 차량 시나리오는 Isaac Sim에서 병행 검증하자고 제안했습니다. 시뮬레이션은 팀원 이준서가 구현했습니다.

## 화물 측정 시연

<img src="발표자료/07_편하중_편심.png" width="560" alt="측정 스테이션이 상자와 파렛트를 검출하고 오른쪽 편하중으로 판정한 화면">

실물 화물 측정 스테이션의 오른쪽 편하중(`ECCENTRIC right`) 판정 화면입니다. [무부하 주행 및 포크 승강 시연 기록](firmware/esp32/motor_controller/README.md#무부하-통합-시나리오-시연)

## 시스템 구성

```mermaid
flowchart TD
    Station["화물 측정 스테이션<br/>카메라, 거리계, RTMDet"] -->|REST 측정 결과| Backend["Spring Boot<br/>적재 위치 계산, 작업 배정"]
    Backend -->|작업, 상태 저장| DB["MySQL"]
    Backend <-->|REST, WebSocket| UI["Next.js 관제"]
    Backend <-->|MQTT 명령, 상태| Broker["Mosquitto"]
    Broker <-->|MQTT| Jetson["Jetson Orin Nano<br/>ROS 2, Nav2, UART 브리지"]
    Broker <-->|MQTT| Sim["Isaac Sim<br/>가상 창고, 다중 차량"]
    Jetson <-->|UART 명령, 응답| ESP["ESP32-S3<br/>ESP-IDF, FreeRTOS"]
    ESP --> Motors["DC 구동, 서보 조향, 스텝모터 포크"]
    ESP -->|USB 센서 데이터| Jetson
```

| 기술 | 적용 범위 |
| --- | --- |
| **ESP32-S3, ESP-IDF, FreeRTOS** | UART 수신과 모터 제어를 태스크로 나누고 큐로 전달합니다. 구동, 조향에는 최신 명령만 적용하고, 유효한 명령이 500 ms 동안 들어오지 않으면 워치독으로 구동을 정지합니다. |
| **Jetson Orin Nano, ROS 2 Humble, Nav2** | 경로 추종과 주행 명령을 처리합니다. UART 브리지가 주행 및 포크 명령과 응답을 중계하고, 센서 데이터는 별도 USB 링크로 받습니다. |
| **RTMDet, OpenCV, TensorRT** | 측정 스테이션에서 화물과 파렛트를 검출합니다. Jetson에서는 TensorRT FP16 추론으로 포크 정렬에 필요한 파렛트 구멍을 검출합니다. |
| **Spring Boot, MySQL, Mosquitto, Next.js** | 작업 배정과 상태 저장, MQTT 차량 연동, 웹 관제를 구현했습니다. |
| **Isaac Sim** | 가상 창고에서 주행과 다중 차량 시나리오를 검증합니다. |

## ESP32-S3에서 FreeRTOS를 사용한 이유

- **UART 수신과 모터 제어 분리** — 통신 태스크는 UART 프레임을 읽고 CRC와 값 범위를 검사합니다. 유효한 주행 명령은 큐에 넘기고, 모터 태스크가 DC 모터와 조향 서보를 갱신합니다. UART 입력 처리와 모터 출력 갱신을 별도 태스크에서 맡겨, 통신 코드가 주행 모터를 직접 제어하는 경로를 줄였습니다. [통신 태스크](firmware/esp32/motor_controller/main/task_comm.c) / [모터 태스크](firmware/esp32/motor_controller/main/task_motor.c)
- **주행 명령에는 길이 1의 큐** — 운전자가 방향을 바꾸거나 정지 명령을 보냈을 때 이전 입력을 순서대로 재생할 필요가 없어서 `xQueueOverwrite()`로 최신 주행 명령만 보관했습니다. 모터 태스크는 새 명령이 500 ms 동안 들어오지 않으면 워치독으로 구동을 정지합니다. [큐 및 워치독 구현](firmware/esp32/motor_controller/main/task_motor.c) / [타임아웃 설정](firmware/esp32/motor_controller/main/config.h)
- **포크의 펄스 생성과 동작 완료를 분리** — 포크 스텝모터의 STEP 펄스는 하드웨어 타이머(GPTimer)로 생성하고, 별도 FreeRTOS 태스크에서 가감속과 이동 상태를 처리합니다. UART의 `ACK`는 명령 접수를 알리고, 포크의 이동 완료는 `DONE`으로 따로 보고합니다. [스텝모터 구현](firmware/esp32/motor_controller/main/stepper_motor.c) / [UART 프로토콜](firmware/esp32/motor_controller/README.md)

## 트러블슈팅

### 큰 조향 명령에서 UART 브리지가 종료된 문제

1. **증상** — 실차 랩 주행 3회에서 서보가 꺾이지 않았고 휠 엔코더 값은 0이었습니다. 다른 ROS 2 노드는 계속 동작했습니다.
2. **확인한 근거와 원인** — `teleop.yaml`의 조향 운전 범위만 ±58°로 넓힌 상태였습니다. 첫 큰 조향 명령이 `protocol.py`의 UART 허용 범위를 넘자 `encode_command()`가 타이머 콜백 안에서 `ValueError`를 발생시켜 브리지가 종료됐습니다. [브리지 코드의 장애 기록](ros2_ws/src/forklift_teleop/forklift_teleop/uart_teleop_bridge.py)
3. **조치** — 튜닝에 사용하는 운전 범위와 펌웨어 및 UART 프레임의 허용 범위를 구분했습니다. 브리지가 시작할 때 두 범위를 비교해, 설정이 허용 범위를 벗어나면 주행 전에 오류를 알리도록 했습니다. [펌웨어의 UART 명령 규격](firmware/esp32/motor_controller/README.md#uart-명령)
4. **재검증** — 프로토콜 단위 테스트에서 허용 범위의 양 끝값은 인코딩되고, 범위 밖 값은 거부되는지 확인했습니다. [경곗값 테스트](ros2_ws/src/forklift_teleop/test/test_protocol.py)

### 발표 시연 연습 중 포크가 움직이지 않은 문제

1. **증상** — 발표 시연 연습 중 포크 제어 신호가 전달됐지만 포크가 움직이지 않았습니다.
2. **확인한 근거** — 멀티미터로 포크 스텝모터 드라이버(TMC2209)의 단자를 측정한 결과, 전압이 인가되지 않은 상태임을 확인했습니다.
3. **원인 판단** — 12 V 배터리 팩의 양극과 음극을 반대로 연결했을 가능성을 가장 유력하게 봤습니다. 단자 전압 측정으로 확인한 범위는 전압이 인가되지 않았다는 점까지입니다. [포크 구동부 구성](firmware/esp32/motor_controller/README.md#하드웨어-연결)

## 검증과 결과

| 검증 대상 및 조건 | 목표 또는 기대 동작 | 확인 결과 |
| --- | --- | --- |
| 임베디드 통합, 1/10 차량의 구동 바퀴를 띄운 무부하 벤치 시험 | 전진 구동 → 정지 → 포크 상승 | 순차 동작과 포크의 `RUNNING → DONE` 전환 확인. [실물 시험 기록](firmware/esp32/motor_controller/README.md#검증-결과와-범위) |
| UART, 주행 명령 변환, 장비 없는 Python 단위 테스트 | CRC 오류 거부, 승강 명령 및 응답 처리, 오래된 주행 명령의 정지 처리 | 프로토콜, 구동 매핑 테스트 **95건 통과**. [테스트 코드](ros2_ws/src/forklift_teleop/test) |
| 팀 측정 스테이션, 실물 상자 3종의 너비와 높이를 미니어처 치수로 환산 | 절대 오차 4 mm 이하 | 평균 절대 오차 **0.66 mm**. [측정 조건과 결과](docs/ai/station-dim-eval-plan.md) |
| 팀 온보드 비전, Jetson Orin Nano, TensorRT FP16, 예열 후 200회 | 전처리부터 후처리까지 100 ms 이하 | **44.96 ms (22.2 fps)**. [실기기 측정 보고서](docs/ai/detection-fps-report.md) |

무부하 벤치 시험에서는 UART 명령에 대한 모터 동작과 상태 응답을 확인했습니다. 지면에서의 주행 시험과 가상 창고에서의 다중 차량 시나리오는 각각 [실차 주행 기록](docs/2026-08-07-실차튜닝-보고서.md)과 [Isaac Sim 실행 절차](isaac_sim/nav2/START_HERE.md)에서 확인할 수 있습니다.

## 실행 및 확인 방법

### 장비 없이 UART, 구동 매핑 테스트

Python 3.10 환경에서 저장소 루트를 기준으로 실행합니다.

```bash
cd ros2_ws/src/forklift_teleop
python -m pip install pytest PyYAML
python -m pytest test/test_protocol.py test/test_mapping.py
```

### ESP32-S3 펌웨어 빌드

ESP-IDF 5.5.5 환경을 활성화한 뒤 저장소 루트에서 실행합니다.

```bash
cd firmware/esp32/motor_controller
idf.py set-target esp32s3
idf.py build
```

실물 연동에는 Jetson Orin Nano(ROS 2 Humble), ESP32-S3, 모터와 하한 스위치가 필요합니다. 대회 제출본은 부팅 시 자동 호밍을 비활성화한 설정이며, UART의 `HOME`과 `INITIALIZE`로 호밍을 요청할 수 있습니다. [펌웨어 핀맵, UART 패킷, 실물 확인 절차](firmware/esp32/motor_controller/README.md), [Jetson 브리지 실행](ros2_ws/src/forklift_teleop/README.md)

### 상세 문서

- [요구사항 및 개발 일정](docs/요구사항명세서.md), [팀 아키텍처](https://github.com/bjs0306b/fast-autonomous-forklift/blob/develop/docs/%EC%95%84%ED%82%A4%ED%85%8D%EC%B2%98-%EB%8B%A4%EC%9D%B4%EC%96%B4%EA%B7%B8%EB%9E%A8.md)
- [백엔드 실행, API 및 MQTT 검증 (기존 제출본 README)](https://github.com/JEONEMB/ESW2026Contest_free_F.A.S.T/blob/46ea2901891960b204814620ca4e7077e0404ed5/README.md), [MQTT 브로커 실행](infra/mqtt/README.md), [관제 화면 실행](frontend/monitoring-control-system/README.md)
