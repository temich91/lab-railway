Проверки обновлённой версии

13 сценариев запускаются в режиме all: cheapest_train, custom_times, distributed, failures, impossible_deadline, multi_hop, normal, overweight, partition_ready_time, remote_pickup, rollback, two_tracks, wagon_reuse.

Название distributed — имя набора входных данных; в этой проверке запуск выполняется на одной машине. Запуск на двух физических машинах не проверен.

check_results.py проверяет непрерывность маршрутов, вместимость станций с учётом стоянок, интервалы попутных и встречных поездов, время движения, сроки доставки, интервалы отказов и подачу пустого состава.

Для повторного запуска сценария:
java -jar railway-mas.jar --mode all --config examples/remote_pickup/input.json --output examples/remote_pickup

Затем python tests/check_results.py.
