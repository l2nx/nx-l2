set -u
C=0
if [ "$1" = units ]; then
bash bench/part.sh green 60 :engine:core:test '*persistence*' '*SessionTest' || C=1
bash bench/part.sh green 150 :chronicles:high-five:server:test '*.character.*' '*DisconnectionTest' '*LastSavesLimitTest' '*WriteBehindSystemTest' '*LinkedMoveFlowsTest' '*HeldAgainTest' '*WorldLifecycleTest' '*PlayerPersistenceManagerTest' '*CharacterLoop*' || C=1
else bash bench/silent.sh; fi
exit $C
